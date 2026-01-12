package br.com.assinaturas.scheduler;

import br.com.assinaturas.entity.Subscription;
import br.com.assinaturas.messaging.dto.SubscriptionRenewalCommand;
import br.com.assinaturas.messaging.producer.RenewalProducer;
import br.com.assinaturas.repository.SubscriptionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubscriptionRenewalSchedulerTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private RenewalProducer renewalProducer;

    @InjectMocks
    private SubscriptionRenewalScheduler scheduler;

    private UUID subscriptionId1;
    private UUID subscriptionId2;

    @BeforeEach
    void setUp() {
        subscriptionId1 = UUID.randomUUID();
        subscriptionId2 = UUID.randomUUID();
        ReflectionTestUtils.setField(scheduler, "batchSize", 100);
    }

    @Test
    void shouldProcessExpiredSubscriptions() {
        Subscription subscription1 = Subscription.builder()
            .id(subscriptionId1)
            .renewalFailures(0)
            .build();
        Subscription subscription2 = Subscription.builder()
            .id(subscriptionId2)
            .renewalFailures(1)
            .build();

        List<Subscription> expiredSubscriptions = Arrays.asList(subscription1, subscription2);

        when(subscriptionRepository.findExpiredActiveSubscriptions(any(LocalDate.class), anyInt()))
            .thenReturn(expiredSubscriptions);

        scheduler.processExpiredSubscriptions();

        ArgumentCaptor<SubscriptionRenewalCommand> commandCaptor = ArgumentCaptor.forClass(SubscriptionRenewalCommand.class);
        verify(renewalProducer, times(2)).sendRenewalCommand(commandCaptor.capture());

        List<SubscriptionRenewalCommand> commands = commandCaptor.getAllValues();
        assertEquals(2, commands.size());
        assertEquals(subscriptionId1, commands.get(0).getSubscriptionId());
        assertEquals(1, commands.get(0).getRenewalAttemptNumber());
        assertEquals(subscriptionId2, commands.get(1).getSubscriptionId());
        assertEquals(2, commands.get(1).getRenewalAttemptNumber());
    }

    @Test
    void shouldNotProcessWhenNoExpiredSubscriptions() {
        when(subscriptionRepository.findExpiredActiveSubscriptions(any(LocalDate.class), anyInt()))
            .thenReturn(Collections.emptyList());

        scheduler.processExpiredSubscriptions();

        verify(renewalProducer, never()).sendRenewalCommand(any());
    }

    @Test
    void shouldHandleExceptionWhenSendingCommand() {
        Subscription subscription = Subscription.builder()
            .id(subscriptionId1)
            .renewalFailures(0)
            .build();

        when(subscriptionRepository.findExpiredActiveSubscriptions(any(LocalDate.class), anyInt()))
            .thenReturn(Collections.singletonList(subscription));

        doThrow(new RuntimeException("Erro ao enviar comando"))
            .when(renewalProducer).sendRenewalCommand(any());

        scheduler.processExpiredSubscriptions();

        verify(renewalProducer, times(1)).sendRenewalCommand(any());
    }
}


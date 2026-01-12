package br.com.assinaturas.messaging.consumer;

import br.com.assinaturas.exception.BusinessException;
import br.com.assinaturas.messaging.dto.SubscriptionRenewalCommand;
import br.com.assinaturas.service.SubscriptionService;
import io.micrometer.core.instrument.Counter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RenewalConsumerTest {

    @Mock
    private SubscriptionService subscriptionService;

    @Mock
    private Counter renewalProcessingErrorCounter;

    @Mock
    private Counter renewalBusinessErrorCounter;

    @InjectMocks
    private RenewalConsumer consumer;

    private UUID subscriptionId;
    private SubscriptionRenewalCommand command;

    @BeforeEach
    void setUp() {
        subscriptionId = UUID.randomUUID();
        command = SubscriptionRenewalCommand.builder()
            .subscriptionId(subscriptionId)
            .renewalAttemptNumber(1)
            .build();
    }

    @Test
    void shouldProcessRenewalSuccessfully() {
        doNothing().when(subscriptionService).renewSubscription(subscriptionId, 1);

        consumer.processRenewal(command);

        verify(subscriptionService, times(1)).renewSubscription(subscriptionId, 1);
        verify(renewalProcessingErrorCounter, never()).increment();
        verify(renewalBusinessErrorCounter, never()).increment();
    }

    @Test
    void shouldHandleBusinessException() {
        BusinessException businessException = new BusinessException("TEST_ERROR", "Erro de teste");
        doThrow(businessException).when(subscriptionService).renewSubscription(subscriptionId, 1);

        consumer.processRenewal(command);

        verify(subscriptionService, times(1)).renewSubscription(subscriptionId, 1);
    }

    @Test
    void shouldHandleGenericExceptionAndRethrow() {
        RuntimeException runtimeException = new RuntimeException("Erro inesperado");
        doThrow(runtimeException).when(subscriptionService).renewSubscription(subscriptionId, 1);

        assertThrows(RuntimeException.class, () -> consumer.processRenewal(command));

        verify(subscriptionService, times(1)).renewSubscription(subscriptionId, 1);
    }
}


package br.com.assinaturas.messaging.producer;

import br.com.assinaturas.messaging.dto.SubscriptionRenewalCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RenewalProducerTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private RenewalProducer renewalProducer;

    private UUID subscriptionId;
    private SubscriptionRenewalCommand command;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(renewalProducer, "exchange", "subscription.exchange");
        ReflectionTestUtils.setField(renewalProducer, "routingKey", "subscription.renewal");
        
        subscriptionId = UUID.randomUUID();
        command = SubscriptionRenewalCommand.builder()
            .subscriptionId(subscriptionId)
            .renewalAttemptNumber(1)
            .build();
    }

    @Test
    void shouldSendRenewalCommandToRabbitMQ() {
        renewalProducer.sendRenewalCommand(command);

        ArgumentCaptor<SubscriptionRenewalCommand> commandCaptor = ArgumentCaptor.forClass(SubscriptionRenewalCommand.class);
        verify(rabbitTemplate, times(1)).convertAndSend(
            eq("subscription.exchange"),
            eq("subscription.renewal"),
            commandCaptor.capture()
        );

        SubscriptionRenewalCommand sentCommand = commandCaptor.getValue();
        assertEquals(subscriptionId, sentCommand.getSubscriptionId());
        assertEquals(1, sentCommand.getRenewalAttemptNumber());
    }

    @Test
    void shouldUseCorrectExchangeAndRoutingKey() {
        renewalProducer.sendRenewalCommand(command);

        verify(rabbitTemplate, times(1)).convertAndSend(
            eq("subscription.exchange"),
            eq("subscription.renewal"),
            any(SubscriptionRenewalCommand.class)
        );
    }

    @Test
    void shouldSendCommandWithCorrectData() {
        SubscriptionRenewalCommand customCommand = SubscriptionRenewalCommand.builder()
            .subscriptionId(UUID.randomUUID())
            .renewalAttemptNumber(3)
            .build();

        renewalProducer.sendRenewalCommand(customCommand);

        ArgumentCaptor<SubscriptionRenewalCommand> commandCaptor = ArgumentCaptor.forClass(SubscriptionRenewalCommand.class);
        verify(rabbitTemplate).convertAndSend(anyString(), anyString(), commandCaptor.capture());

        SubscriptionRenewalCommand sentCommand = commandCaptor.getValue();
        assertEquals(customCommand.getSubscriptionId(), sentCommand.getSubscriptionId());
        assertEquals(3, sentCommand.getRenewalAttemptNumber());
    }
}


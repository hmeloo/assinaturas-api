package br.com.assinaturas.messaging.producer;

import br.com.assinaturas.messaging.dto.SubscriptionRenewalCommand;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class RenewalProducer {

    private final RabbitTemplate rabbitTemplate;

    @Value("${app.rabbitmq.exchange:subscription.exchange}")
    private String exchange;

    @Value("${app.rabbitmq.renewal.routing-key:subscription.renewal}")
    private String routingKey;

    public void sendRenewalCommand(SubscriptionRenewalCommand command) {
        log.debug("Enviando comando de renovação: {}", command);
        rabbitTemplate.convertAndSend(exchange, routingKey, command);
    }
}


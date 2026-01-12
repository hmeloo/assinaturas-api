package br.com.assinaturas.messaging.consumer;

import br.com.assinaturas.messaging.dto.SubscriptionRenewalCommand;
import br.com.assinaturas.service.SubscriptionService;
import io.micrometer.core.instrument.Counter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class RenewalConsumer {

    private final SubscriptionService subscriptionService;
    private final Counter renewalProcessingErrorCounter;
    private final Counter renewalBusinessErrorCounter;

    @RabbitListener(queues = "${app.rabbitmq.renewal.queue:subscription.renewal.queue}")
    public void processRenewal(SubscriptionRenewalCommand command) {
        if (command == null) {
            renewalProcessingErrorCounter.increment();
            log.error("Comando de renovação é null");
            throw new IllegalArgumentException("Comando de renovação não pode ser null");
        }

        if (command.getSubscriptionId() == null) {
            renewalProcessingErrorCounter.increment();
            log.error("SubscriptionId é null");
            throw new IllegalArgumentException("SubscriptionId não pode ser null");
        }

        if (command.getRenewalAttemptNumber() == null || command.getRenewalAttemptNumber() < 1) {
            renewalProcessingErrorCounter.increment();
            log.error("RenewalAttemptNumber inválido: {} para subscriptionId: {}", 
                command.getRenewalAttemptNumber(), command.getSubscriptionId());
            throw new IllegalArgumentException("RenewalAttemptNumber deve ser >= 1, recebido: " + command.getRenewalAttemptNumber());
        }


        try {
            subscriptionService.renewSubscription(command.getSubscriptionId(), command.getRenewalAttemptNumber());
        } catch (br.com.assinaturas.exception.BusinessException e) {
            renewalBusinessErrorCounter.increment();
            log.warn("Erro de negócio na renovação: subscriptionId={}, error={}", 
                command.getSubscriptionId(), e.getMessage());
        } catch (Exception e) {
            renewalProcessingErrorCounter.increment();
            log.error("Erro na renovação: subscriptionId={}", command.getSubscriptionId(), e);
            throw e;
        }
    }
}


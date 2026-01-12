package br.com.assinaturas.scheduler;

import br.com.assinaturas.messaging.dto.SubscriptionRenewalCommand;
import br.com.assinaturas.messaging.producer.RenewalProducer;
import br.com.assinaturas.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
@RequiredArgsConstructor
@Slf4j
public class SubscriptionRenewalScheduler {

    private final SubscriptionRepository subscriptionRepository;
    private final RenewalProducer renewalProducer;

    @Value("${app.subscription.renewal.batch-size:100}")
    private int batchSize;

    @Scheduled(cron = "${app.subscription.renewal.cron:0 0 0 * * *}")
    public void processExpiredSubscriptions() {
        LocalDate today = LocalDate.now();
        var expiredSubscriptions = subscriptionRepository.findExpiredActiveSubscriptions(today, batchSize);

        if (expiredSubscriptions.isEmpty()) {
            return;
        }

        log.info("Processando {} assinaturas vencidas", expiredSubscriptions.size());

        int successCount = 0;
        int failureCount = 0;

        for (var subscription : expiredSubscriptions) {
            try {
                SubscriptionRenewalCommand command = SubscriptionRenewalCommand.builder()
                    .subscriptionId(subscription.getId())
                    .renewalAttemptNumber(subscription.getRenewalFailures() + 1)
                    .build();

                renewalProducer.sendRenewalCommand(command);
                successCount++;
            } catch (Exception e) {
                failureCount++;
                log.error("Erro ao enviar comando de renovação: subscriptionId={}", subscription.getId(), e);
            }
        }

        log.info("Renovações processadas: {} sucessos, {} falhas", successCount, failureCount);
    }
}


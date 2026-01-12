package br.com.assinaturas.service;

import br.com.assinaturas.scheduler.SubscriptionRenewalScheduler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class SchedulerService {

    private final SubscriptionRenewalScheduler subscriptionRenewalScheduler;

    public void triggerRenewalProcess() {
        subscriptionRenewalScheduler.processExpiredSubscriptions();
    }
}

package br.com.assinaturas.service;

import br.com.assinaturas.dto.request.CreateSubscriptionRequest;
import br.com.assinaturas.dto.response.SubscriptionResponse;
import br.com.assinaturas.entity.Plan;
import br.com.assinaturas.entity.Subscription;
import br.com.assinaturas.entity.SubscriptionStatus;
import br.com.assinaturas.exception.BusinessException;
import br.com.assinaturas.exception.ErrorMessages;
import br.com.assinaturas.mapper.SubscriptionMapper;
import br.com.assinaturas.repository.SubscriptionRepository;
import br.com.assinaturas.repository.UserRepository;
import io.micrometer.core.instrument.Counter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionService {

    private static final int MAX_RENEWAL_FAILURES = 3;
    private static final int MAX_START_DATE_PAST_DAYS = 30;
    private static final int MAX_START_DATE_FUTURE_DAYS = 90;

    private final SubscriptionRepository subscriptionRepository;
    private final UserRepository userRepository;
    private final SubscriptionMapper subscriptionMapper;
    private final PaymentGatewayService paymentGatewayService;
    private final PaymentAttemptService paymentAttemptService;
    private final Counter renewSuccessCounter;
    private final Counter renewFailedCounter;
    private final Counter subscriptionSuspendedCounter;
    private final Counter subscriptionCreatedCounter;
    private final Counter subscriptionCanceledCounter;
    private final CacheManager cacheManager;

    @Transactional
    @CacheEvict(value = "activeSubscription", key = "'active:' + #userId")
    public SubscriptionResponse create(UUID userId, CreateSubscriptionRequest request) {

        if (!userRepository.existsById(userId)) {
            throw new BusinessException("USER_NOT_FOUND", ErrorMessages.USER_NOT_FOUND);
        }

        Plan plan = request.getPlan();
        if (plan == null) {
            String availablePlans = String.join(", ", Arrays.stream(Plan.values())
                .map(Plan::name)
                .toArray(String[]::new));
            throw new BusinessException("INVALID_PLAN", ErrorMessages.invalidPlanWithAvailable(availablePlans));
        }

        subscriptionRepository.findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE)
            .ifPresent(existing -> {
                throw new BusinessException("ACTIVE_SUBSCRIPTION_EXISTS", ErrorMessages.ACTIVE_SUBSCRIPTION_EXISTS);
            });

        LocalDate startDate = request.getStartDate();
        LocalDate today = LocalDate.now();

        if (startDate.isBefore(today.minusDays(MAX_START_DATE_PAST_DAYS))) {
            throw new BusinessException("INVALID_START_DATE", ErrorMessages.invalidStartDatePast(MAX_START_DATE_PAST_DAYS));
        }

        if (startDate.isAfter(today.plusDays(MAX_START_DATE_FUTURE_DAYS))) {
            throw new BusinessException("INVALID_START_DATE", ErrorMessages.invalidStartDateFuture(MAX_START_DATE_FUTURE_DAYS));
        }

        LocalDate expirationDate = startDate.plusMonths(1);

        Subscription subscription = Subscription.builder()
            .userId(userId)
            .plan(plan)
            .startDate(request.getStartDate())
            .expirationDate(expirationDate)
            .status(SubscriptionStatus.ACTIVE)
            .renewalFailures(0)
            .build();

        subscription = subscriptionRepository.save(subscription);
        subscriptionCreatedCounter.increment();
        log.info("Assinatura criada: id={}, userId={}, plan={}", subscription.getId(), userId, plan);

        return subscriptionMapper.toResponse(subscription);
    }

    @Cacheable(value = "activeSubscription", key = "'active:' + #userId", unless = "#result == null")
    public SubscriptionResponse findActiveByUserId(UUID userId) {

        if (!userRepository.existsById(userId)) {
            throw new BusinessException("USER_NOT_FOUND", ErrorMessages.USER_NOT_FOUND);
        }

        return subscriptionRepository
            .findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE)
            .map(subscriptionMapper::toResponse)
            .orElse(null);
    }

    @Transactional
    @CacheEvict(value = "activeSubscription", key = "'active:' + #userId")
    public SubscriptionResponse cancel(UUID userId, UUID subscriptionId) {

        Subscription subscription = subscriptionRepository.findById(subscriptionId)
            .orElseThrow(() -> new BusinessException("SUBSCRIPTION_NOT_FOUND", ErrorMessages.SUBSCRIPTION_NOT_FOUND));

        if (!subscription.getUserId().equals(userId)) {
            throw new BusinessException("SUBSCRIPTION_ACCESS_DENIED", ErrorMessages.SUBSCRIPTION_ACCESS_DENIED);
        }

        if (subscription.getStatus() == SubscriptionStatus.CANCELED) {
            throw new BusinessException("SUBSCRIPTION_ALREADY_CANCELED", ErrorMessages.SUBSCRIPTION_ALREADY_CANCELED);
        }

        subscription.setStatus(SubscriptionStatus.CANCELED);
        subscription.setCanceledAt(Instant.now());
        subscription = subscriptionRepository.save(subscription);
        subscriptionCanceledCounter.increment();

        log.info("Assinatura cancelada: id={}, acesso até={}", subscriptionId, subscription.getExpirationDate());
        return subscriptionMapper.toResponse(subscription);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void renewSubscription(UUID subscriptionId, Integer renewalAttemptNumber) {

        Subscription subscription = subscriptionRepository
            .findByIdAndStatusForUpdate(subscriptionId, SubscriptionStatus.ACTIVE)
            .orElse(null);

        if (subscription == null) {
            log.warn("Assinatura não encontrada ou inativa: {}", subscriptionId);
            return;
        }

        UUID userId = subscription.getUserId();
        LocalDate currentExpirationDate = subscription.getExpirationDate();
        int currentFailures = subscription.getRenewalFailures();
        int nextExpectedAttempt = currentFailures + 1;
        
        if (!renewalAttemptNumber.equals(nextExpectedAttempt)) {
            log.warn("Número de tentativa inconsistente: esperado {}, recebido {} para assinatura {}", 
                nextExpectedAttempt, renewalAttemptNumber, subscriptionId);
            return;
        }

        boolean paymentSuccess = paymentGatewayService.processPayment(subscriptionId, currentFailures);

        if (paymentSuccess) {
            LocalDate newExpirationDate = currentExpirationDate.plusMonths(1);
            subscription.setExpirationDate(newExpirationDate);
            subscription.setRenewalFailures(0);
            subscription.setStatus(SubscriptionStatus.ACTIVE);
            paymentAttemptService.recordAttempt(subscriptionId, renewalAttemptNumber, 
                br.com.assinaturas.entity.PaymentStatus.SUCCESS, null);
            renewSuccessCounter.increment();
            log.info("Assinatura renovada: id={}, dataExpiração={}", subscriptionId, newExpirationDate);
        } else {
            int newFailures = currentFailures + 1;
            subscription.setRenewalFailures(newFailures);

            if (newFailures >= MAX_RENEWAL_FAILURES) {
                subscription.setStatus(SubscriptionStatus.SUSPENDED);
                subscriptionSuspendedCounter.increment();
                log.warn("Assinatura suspensa: id={}, falhas={}", subscriptionId, newFailures);
            }

            paymentAttemptService.recordAttempt(subscriptionId, renewalAttemptNumber, 
                br.com.assinaturas.entity.PaymentStatus.FAILED, "Falha no processamento de pagamento");
            renewFailedCounter.increment();
            log.warn("Renovação falhou: id={}, falhas={}", subscriptionId, newFailures);
        }

        subscriptionRepository.save(subscription);
        subscriptionRepository.flush();
        
        invalidateActiveSubscriptionCache(userId);
    }

    private void invalidateActiveSubscriptionCache(UUID userId) {
        if (cacheManager != null) {
            var cache = cacheManager.getCache("activeSubscription");
            if (cache != null) {
                cache.evict("active:" + userId);
            }
        }
    }
}


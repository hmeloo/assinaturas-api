package br.com.assinaturas.service;

import br.com.assinaturas.entity.PaymentAttempt;
import br.com.assinaturas.entity.PaymentStatus;
import br.com.assinaturas.repository.PaymentAttemptRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentAttemptService {

    private final PaymentAttemptRepository paymentAttemptRepository;

    @Transactional
    public PaymentAttempt recordAttempt(UUID subscriptionId, Integer renewalAttemptNumber, PaymentStatus status, String failureReason) {
        PaymentAttempt attempt = PaymentAttempt.builder()
            .subscriptionId(subscriptionId)
            .attemptNumber(renewalAttemptNumber)
            .status(status)
            .failureReason(failureReason)
            .build();

        attempt = paymentAttemptRepository.save(attempt);
        log.debug("Tentativa de pagamento registrada: {} para assinatura: {}", attempt.getId(), subscriptionId);
        return attempt;
    }
}


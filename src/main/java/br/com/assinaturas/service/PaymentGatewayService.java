package br.com.assinaturas.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentGatewayService {

    @Value("${app.payment.gateway.mode:ALWAYS_SUCCESS}")
    private String paymentModeProperty;

    @Value("${app.payment.gateway.max-failures-before-success:0}")
    private int maxFailuresBeforeSuccess;

    public boolean processPayment(UUID subscriptionId, int currentFailures) {

        PaymentMode mode = PaymentMode.fromString(paymentModeProperty);
        if (mode == null) {
            log.warn("Modo de pagamento inválido: {}. Usando ALWAYS_SUCCESS", paymentModeProperty);
            mode = PaymentMode.ALWAYS_SUCCESS;
        }

        boolean success = switch (mode) {
            case ALWAYS_SUCCESS -> true;
            case ALWAYS_FAIL -> false;
            case FAIL_THEN_SUCCEED -> currentFailures >= maxFailuresBeforeSuccess;
        };

        if (success) {
            log.info("Pagamento aprovado: subscriptionId={}", subscriptionId);
        } else {
            log.warn("Pagamento recusado: subscriptionId={}, tentativa={}", subscriptionId, currentFailures + 1);
        }

        return success;
    }
}


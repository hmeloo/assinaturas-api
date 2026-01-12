package br.com.assinaturas.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(MockitoExtension.class)
class PaymentGatewayServiceTest {

    @InjectMocks
    private PaymentGatewayService paymentGatewayService;

    private UUID subscriptionId;

    @BeforeEach
    void setUp() {
        subscriptionId = UUID.randomUUID();
    }

    @Test
    void shouldProcessPaymentSuccessfullyWithAlwaysSuccessMode() {
        ReflectionTestUtils.setField(paymentGatewayService, "paymentModeProperty", "ALWAYS_SUCCESS");
        ReflectionTestUtils.setField(paymentGatewayService, "maxFailuresBeforeSuccess", 0);

        boolean result = paymentGatewayService.processPayment(subscriptionId, 0);

        assertTrue(result);
    }

    @Test
    void shouldFailPaymentWithAlwaysFailMode() {
        ReflectionTestUtils.setField(paymentGatewayService, "paymentModeProperty", "ALWAYS_FAIL");
        ReflectionTestUtils.setField(paymentGatewayService, "maxFailuresBeforeSuccess", 0);

        boolean result = paymentGatewayService.processPayment(subscriptionId, 0);

        assertFalse(result);
    }

    @Test
    void shouldFailThenSucceedWithFailThenSucceedMode() {
        ReflectionTestUtils.setField(paymentGatewayService, "paymentModeProperty", "FAIL_THEN_SUCCEED");
        ReflectionTestUtils.setField(paymentGatewayService, "maxFailuresBeforeSuccess", 2);

        assertFalse(paymentGatewayService.processPayment(subscriptionId, 0));
        assertFalse(paymentGatewayService.processPayment(subscriptionId, 1));
        assertTrue(paymentGatewayService.processPayment(subscriptionId, 2));
        assertTrue(paymentGatewayService.processPayment(subscriptionId, 3));
    }

    @Test
    void shouldUseDefaultModeWhenUnknownMode() {
        ReflectionTestUtils.setField(paymentGatewayService, "paymentModeProperty", "UNKNOWN_MODE");
        ReflectionTestUtils.setField(paymentGatewayService, "maxFailuresBeforeSuccess", 0);

        boolean result = paymentGatewayService.processPayment(subscriptionId, 0);

        assertTrue(result);
    }

    @Test
    void shouldHandleCaseInsensitiveMode() {
        ReflectionTestUtils.setField(paymentGatewayService, "paymentModeProperty", "always_fail");
        ReflectionTestUtils.setField(paymentGatewayService, "maxFailuresBeforeSuccess", 0);

        boolean result = paymentGatewayService.processPayment(subscriptionId, 0);

        assertFalse(result);
    }
}


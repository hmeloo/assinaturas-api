package br.com.assinaturas.service;

import br.com.assinaturas.entity.PaymentAttempt;
import br.com.assinaturas.entity.PaymentStatus;
import br.com.assinaturas.repository.PaymentAttemptRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentAttemptServiceTest {

    @Mock
    private PaymentAttemptRepository paymentAttemptRepository;

    @InjectMocks
    private PaymentAttemptService paymentAttemptService;

    private UUID subscriptionId;

    @BeforeEach
    void setUp() {
        subscriptionId = UUID.randomUUID();
    }

    @Test
    void shouldRecordSuccessfulPaymentAttempt() {
        when(paymentAttemptRepository.save(any(PaymentAttempt.class))).thenAnswer(invocation -> {
            PaymentAttempt a = invocation.getArgument(0);
            a.setId(UUID.randomUUID());
            return a;
        });

        PaymentAttempt result = paymentAttemptService.recordAttempt(
            subscriptionId, 1, PaymentStatus.SUCCESS, null);

        assertNotNull(result);
        assertEquals(subscriptionId, result.getSubscriptionId());
        assertEquals(1, result.getAttemptNumber());
        assertEquals(PaymentStatus.SUCCESS, result.getStatus());
        assertNull(result.getFailureReason());
        verify(paymentAttemptRepository).save(any(PaymentAttempt.class));
    }

    @Test
    void shouldRecordFailedPaymentAttempt() {
        when(paymentAttemptRepository.save(any(PaymentAttempt.class))).thenAnswer(invocation -> {
            PaymentAttempt a = invocation.getArgument(0);
            a.setId(UUID.randomUUID());
            return a;
        });

        PaymentAttempt result = paymentAttemptService.recordAttempt(
            subscriptionId, 2, PaymentStatus.FAILED, "Cartão recusado");

        assertNotNull(result);
        assertEquals(subscriptionId, result.getSubscriptionId());
        assertEquals(2, result.getAttemptNumber());
        assertEquals(PaymentStatus.FAILED, result.getStatus());
        assertEquals("Cartão recusado", result.getFailureReason());
        verify(paymentAttemptRepository).save(any(PaymentAttempt.class));
    }
}


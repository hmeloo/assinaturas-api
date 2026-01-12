package br.com.assinaturas.service;

import br.com.assinaturas.dto.request.CreateSubscriptionRequest;
import br.com.assinaturas.dto.response.SubscriptionResponse;
import br.com.assinaturas.entity.Plan;
import br.com.assinaturas.entity.Subscription;
import br.com.assinaturas.entity.SubscriptionStatus;
import br.com.assinaturas.exception.BusinessException;
import br.com.assinaturas.mapper.SubscriptionMapper;
import br.com.assinaturas.repository.SubscriptionRepository;
import br.com.assinaturas.repository.UserRepository;
import io.micrometer.core.instrument.Counter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubscriptionServiceTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private SubscriptionMapper subscriptionMapper;

    @Mock
    private PaymentGatewayService paymentGatewayService;

    @Mock
    private PaymentAttemptService paymentAttemptService;

    @Mock
    private Counter renewSuccessCounter;

    @Mock
    private Counter renewFailedCounter;

    @Mock
    private Counter subscriptionSuspendedCounter;

    @Mock
    private Counter subscriptionCreatedCounter;

    @Mock
    private Counter subscriptionCanceledCounter;

    @InjectMocks
    private SubscriptionService subscriptionService;

    private UUID userId;
    private UUID subscriptionId;
    private CreateSubscriptionRequest request;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        subscriptionId = UUID.randomUUID();
        request = CreateSubscriptionRequest.builder()
                .plan(Plan.BASIC)
                .startDate(LocalDate.now())
                .build();
    }

    @Test
    void shouldCreateSubscriptionSuccessfully() {
        when(userRepository.existsById(userId)).thenReturn(true);
        when(subscriptionRepository.findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE))
                .thenReturn(Optional.empty());

        when(subscriptionRepository.save(any(Subscription.class)))
                .thenAnswer(invocation -> {
                    Subscription sub = invocation.getArgument(0);
                    sub.setId(subscriptionId);
                    return sub;
                });

        when(subscriptionMapper.toResponse(any(Subscription.class)))
                .thenAnswer(invocation -> {
                    Subscription sub = invocation.getArgument(0);
                    return SubscriptionResponse.builder()
                            .id(sub.getId())
                            .userId(sub.getUserId())
                            .plan(sub.getPlan())
                            .status(sub.getStatus())
                            .build();
                });

        SubscriptionResponse response = subscriptionService.create(userId, request);

        assertNotNull(response);
        verify(subscriptionRepository).save(any(Subscription.class));
    }

    @Test
    void shouldThrowExceptionWhenUserNotFound() {
        when(userRepository.existsById(userId)).thenReturn(false);

        assertThrows(BusinessException.class, () -> subscriptionService.create(userId, request));
        verify(subscriptionRepository, never()).save(any());
    }

    @Test
    void shouldThrowExceptionWhenActiveSubscriptionExists() {
        when(userRepository.existsById(userId)).thenReturn(true);

        Subscription existing = Subscription.builder()
                .id(subscriptionId)
                .userId(userId)
                .status(SubscriptionStatus.ACTIVE)
                .build();

        when(subscriptionRepository.findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE))
                .thenReturn(Optional.of(existing));

        assertThrows(BusinessException.class, () -> subscriptionService.create(userId, request));
        verify(subscriptionRepository, never()).save(any());
    }

    @Test
    void shouldCancelSubscriptionSuccessfully() {
        Subscription subscription = Subscription.builder()
                .id(subscriptionId)
                .userId(userId)
                .status(SubscriptionStatus.ACTIVE)
                .expirationDate(LocalDate.now().plusDays(10))
                .build();

        when(subscriptionRepository.findById(subscriptionId)).thenReturn(Optional.of(subscription));

        // ✅ o que você perguntou: retornar o mesmo argumento, só com 1 linha
        when(subscriptionRepository.save(any(Subscription.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        subscriptionService.cancel(userId, subscriptionId);

        assertEquals(SubscriptionStatus.CANCELED, subscription.getStatus());
        assertNotNull(subscription.getCanceledAt());
    }

    @Test
    void shouldSuspendSubscriptionAfterThreeFailures() {
        Subscription subscription = Subscription.builder()
                .id(subscriptionId)
                .userId(userId)
                .status(SubscriptionStatus.ACTIVE)
                .renewalFailures(2)
                .expirationDate(LocalDate.now())
                .build();

        when(subscriptionRepository.findByIdAndStatusForUpdate(subscriptionId, SubscriptionStatus.ACTIVE))
                .thenReturn(Optional.of(subscription));

        when(paymentGatewayService.processPayment(subscriptionId, 2)).thenReturn(false);

        when(subscriptionRepository.save(any(Subscription.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        subscriptionService.renewSubscription(subscriptionId, 3);

        assertEquals(SubscriptionStatus.SUSPENDED, subscription.getStatus());
        assertEquals(3, subscription.getRenewalFailures());
    }

    @Test
    void shouldResetFailuresOnSuccessfulRenewal() {
        Subscription subscription = Subscription.builder()
                .id(subscriptionId)
                .userId(userId)
                .status(SubscriptionStatus.ACTIVE)
                .renewalFailures(2)
                .expirationDate(LocalDate.now())
                .build();

        when(subscriptionRepository.findByIdAndStatusForUpdate(subscriptionId, SubscriptionStatus.ACTIVE))
                .thenReturn(Optional.of(subscription));

        when(paymentGatewayService.processPayment(subscriptionId, 2)).thenReturn(true);

        when(subscriptionRepository.save(any(Subscription.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        subscriptionService.renewSubscription(subscriptionId, 3);

        assertEquals(0, subscription.getRenewalFailures());
        assertEquals(SubscriptionStatus.ACTIVE, subscription.getStatus());
    }

    @Test
    void shouldNotRenewCanceledSubscription() {
        Subscription subscription = Subscription.builder()
                .id(subscriptionId)
                .userId(userId)
                .status(SubscriptionStatus.CANCELED)
                .expirationDate(LocalDate.now())
                .renewalFailures(0)
                .build();

        when(subscriptionRepository.findByIdAndStatusForUpdate(subscriptionId, SubscriptionStatus.ACTIVE))
                .thenReturn(Optional.empty());

        subscriptionService.renewSubscription(subscriptionId, 1);

        verify(paymentGatewayService, never()).processPayment(any(), anyInt());
        verify(subscriptionRepository, never()).save(any());
        assertEquals(SubscriptionStatus.CANCELED, subscription.getStatus());
    }

    @Test
    void shouldNotRenewSuspendedSubscription() {
        Subscription subscription = Subscription.builder()
                .id(subscriptionId)
                .userId(userId)
                .status(SubscriptionStatus.SUSPENDED)
                .expirationDate(LocalDate.now())
                .renewalFailures(3)
                .build();

        when(subscriptionRepository.findByIdAndStatusForUpdate(subscriptionId, SubscriptionStatus.ACTIVE))
                .thenReturn(Optional.empty());

        subscriptionService.renewSubscription(subscriptionId, 4);

        verify(paymentGatewayService, never()).processPayment(any(), anyInt());
        verify(subscriptionRepository, never()).save(any());
        assertEquals(SubscriptionStatus.SUSPENDED, subscription.getStatus());
    }

    @Test
    void shouldValidateStartDateInPast() {
        when(userRepository.existsById(userId)).thenReturn(true);
        when(subscriptionRepository.findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE))
                .thenReturn(Optional.empty());

        CreateSubscriptionRequest invalidRequest = CreateSubscriptionRequest.builder()
                .plan(Plan.BASIC)
                .startDate(LocalDate.now().minusDays(60))
                .build();

        assertThrows(BusinessException.class, () -> subscriptionService.create(userId, invalidRequest));
        verify(subscriptionRepository, never()).save(any());
    }

    @Test
    void shouldValidateStartDateInFuture() {
        when(userRepository.existsById(userId)).thenReturn(true);
        when(subscriptionRepository.findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE))
                .thenReturn(Optional.empty());

        CreateSubscriptionRequest invalidRequest = CreateSubscriptionRequest.builder()
                .plan(Plan.BASIC)
                .startDate(LocalDate.now().plusDays(120))
                .build();

        assertThrows(BusinessException.class, () -> subscriptionService.create(userId, invalidRequest));
        verify(subscriptionRepository, never()).save(any());
    }

    @Test
    void shouldMaintainAccessAfterCancelUntilExpiration() {
        Subscription subscription = Subscription.builder()
                .id(subscriptionId)
                .userId(userId)
                .status(SubscriptionStatus.CANCELED)
                .expirationDate(LocalDate.now().plusDays(5))
                .canceledAt(Instant.now().minusSeconds(3600))
                .build();

        assertTrue(subscription.hasAccess());
    }

    @Test
    void shouldNotHaveAccessAfterExpiration() {
        Subscription subscription = Subscription.builder()
                .id(subscriptionId)
                .userId(userId)
                .status(SubscriptionStatus.ACTIVE)
                .expirationDate(LocalDate.now().minusDays(1))
                .build();

        assertFalse(subscription.hasAccess());
    }

    @Test
    void shouldHaveAccessOnExpirationDate() {
        Subscription subscription = Subscription.builder()
                .id(subscriptionId)
                .userId(userId)
                .status(SubscriptionStatus.ACTIVE)
                .expirationDate(LocalDate.now())
                .build();

        assertTrue(subscription.hasAccess());
    }

    @Test
    void shouldRenewSubscriptionWithExpiredDate() {
        Subscription subscription = Subscription.builder()
                .id(subscriptionId)
                .userId(userId)
                .status(SubscriptionStatus.ACTIVE)
                .expirationDate(LocalDate.now().minusDays(1))
                .renewalFailures(0)
                .build();

        when(subscriptionRepository.findByIdAndStatusForUpdate(subscriptionId, SubscriptionStatus.ACTIVE))
                .thenReturn(Optional.of(subscription));
        when(paymentGatewayService.processPayment(subscriptionId, 0)).thenReturn(true);

        when(subscriptionRepository.save(any(Subscription.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        subscriptionService.renewSubscription(subscriptionId, 1);

        assertTrue(subscription.getExpirationDate().isAfter(LocalDate.now().minusDays(1)));
        assertEquals(0, subscription.getRenewalFailures());
        assertEquals(SubscriptionStatus.ACTIVE, subscription.getStatus());
    }

    @Test
    void shouldFindActiveSubscriptionByUserId() {
        Subscription subscription = Subscription.builder()
                .id(subscriptionId)
                .userId(userId)
                .status(SubscriptionStatus.ACTIVE)
                .plan(Plan.BASIC)
                .build();

        when(userRepository.existsById(userId)).thenReturn(true);
        when(subscriptionRepository.findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE))
                .thenReturn(Optional.of(subscription));

        when(subscriptionMapper.toResponse(subscription))
                .thenReturn(SubscriptionResponse.builder()
                        .id(subscriptionId)
                        .userId(userId)
                        .status(SubscriptionStatus.ACTIVE)
                        .build());

        SubscriptionResponse response = subscriptionService.findActiveByUserId(userId);

        assertNotNull(response);
        assertEquals(subscriptionId, response.getId());
        verify(subscriptionMapper, times(1)).toResponse(subscription);
    }

    @Test
    void shouldReturnNullWhenNoActiveSubscription() {
        when(userRepository.existsById(userId)).thenReturn(true);
        when(subscriptionRepository.findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE))
                .thenReturn(Optional.empty());

        SubscriptionResponse response = subscriptionService.findActiveByUserId(userId);

        assertNull(response);
        verify(subscriptionMapper, never()).toResponse(any());
    }

    @Test
    void shouldThrowExceptionWhenSubscriptionNotFoundOnCancel() {
        when(subscriptionRepository.findById(subscriptionId))
                .thenReturn(Optional.empty());

        assertThrows(BusinessException.class, () -> subscriptionService.cancel(userId, subscriptionId));
        verify(subscriptionCanceledCounter, never()).increment();
    }

    @Test
    void shouldThrowExceptionWhenSubscriptionDoesNotBelongToUser() {
        UUID otherUserId = UUID.randomUUID();
        Subscription subscription = Subscription.builder()
                .id(subscriptionId)
                .userId(otherUserId)
                .status(SubscriptionStatus.ACTIVE)
                .build();

        when(subscriptionRepository.findById(subscriptionId))
                .thenReturn(Optional.of(subscription));

        BusinessException exception = assertThrows(BusinessException.class, () -> subscriptionService.cancel(userId, subscriptionId));
        assertEquals("SUBSCRIPTION_ACCESS_DENIED", exception.getCode());
        verify(subscriptionCanceledCounter, never()).increment();
    }

    @Test
    void shouldThrowExceptionWhenSubscriptionAlreadyCanceled() {
        Subscription subscription = Subscription.builder()
                .id(subscriptionId)
                .userId(userId)
                .status(SubscriptionStatus.CANCELED)
                .canceledAt(Instant.now())
                .build();

        when(subscriptionRepository.findById(subscriptionId))
                .thenReturn(Optional.of(subscription));

        BusinessException exception = assertThrows(BusinessException.class, () -> subscriptionService.cancel(userId, subscriptionId));
        assertEquals("SUBSCRIPTION_ALREADY_CANCELED", exception.getCode());
        verify(subscriptionCanceledCounter, never()).increment();
    }

    @Test
    void shouldIgnoreRenewalWithInconsistentAttemptNumber() {
        Subscription subscription = Subscription.builder()
                .id(subscriptionId)
                .userId(userId)
                .status(SubscriptionStatus.ACTIVE)
                .renewalFailures(0)
                .expirationDate(LocalDate.now())
                .build();

        when(subscriptionRepository.findByIdAndStatusForUpdate(subscriptionId, SubscriptionStatus.ACTIVE))
                .thenReturn(Optional.of(subscription));

        subscriptionService.renewSubscription(subscriptionId, 5);

        verify(paymentGatewayService, never()).processPayment(any(), anyInt());
        verify(subscriptionRepository, never()).save(any(Subscription.class));
        verify(paymentAttemptService, never()).recordAttempt(any(), anyInt(), any(), any());
        verify(renewSuccessCounter, never()).increment();
        verify(renewFailedCounter, never()).increment();
    }

    @Test
    void shouldIncrementFailuresWithoutSuspendingWhenLessThanThree() {
        Subscription subscription = Subscription.builder()
                .id(subscriptionId)
                .userId(userId)
                .status(SubscriptionStatus.ACTIVE)
                .renewalFailures(1)
                .expirationDate(LocalDate.now())
                .build();

        when(subscriptionRepository.findByIdAndStatusForUpdate(subscriptionId, SubscriptionStatus.ACTIVE))
                .thenReturn(Optional.of(subscription));
        when(paymentGatewayService.processPayment(subscriptionId, 1)).thenReturn(false);

        when(subscriptionRepository.save(any(Subscription.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        subscriptionService.renewSubscription(subscriptionId, 2);

        assertEquals(2, subscription.getRenewalFailures());
        assertEquals(SubscriptionStatus.ACTIVE, subscription.getStatus());
    }
}

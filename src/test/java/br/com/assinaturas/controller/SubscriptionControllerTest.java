package br.com.assinaturas.controller;

import br.com.assinaturas.dto.request.CreateSubscriptionRequest;
import br.com.assinaturas.dto.response.SubscriptionResponse;
import br.com.assinaturas.entity.Plan;
import br.com.assinaturas.service.SubscriptionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubscriptionControllerTest {

    @Mock
    private SubscriptionService subscriptionService;

    @InjectMocks
    private SubscriptionController subscriptionController;

    private UUID userId;
    private UUID subscriptionId;
    private CreateSubscriptionRequest createRequest;
    private SubscriptionResponse subscriptionResponse;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        subscriptionId = UUID.randomUUID();
        createRequest = CreateSubscriptionRequest.builder()
            .plan(Plan.BASIC)
            .startDate(LocalDate.now())
            .build();
        subscriptionResponse = SubscriptionResponse.builder()
            .id(subscriptionId)
            .userId(userId)
            .plan(Plan.BASIC)
            .startDate(LocalDate.now())
            .expirationDate(LocalDate.now().plusMonths(1))
            .hasAccess(true)
            .build();
    }

    @Test
    void shouldCreateSubscriptionSuccessfully() {
        when(subscriptionService.create(any(UUID.class), any(CreateSubscriptionRequest.class)))
            .thenReturn(subscriptionResponse);

        ResponseEntity<SubscriptionResponse> response = subscriptionController.create(userId, createRequest);

        assertNotNull(response);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(subscriptionId, response.getBody().getId());
        assertEquals(userId, response.getBody().getUserId());
        verify(subscriptionService, times(1)).create(userId, createRequest);
    }

    @Test
    void shouldFindActiveSubscription() {
        when(subscriptionService.findActiveByUserId(userId)).thenReturn(subscriptionResponse);

        ResponseEntity<SubscriptionResponse> response = subscriptionController.findActive(userId);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(subscriptionId, response.getBody().getId());
        verify(subscriptionService, times(1)).findActiveByUserId(userId);
    }

    @Test
    void shouldReturn404WhenNoActiveSubscription() {
        when(subscriptionService.findActiveByUserId(userId)).thenReturn(null);

        ResponseEntity<SubscriptionResponse> response = subscriptionController.findActive(userId);

        assertNotNull(response);
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertNull(response.getBody());
        verify(subscriptionService, times(1)).findActiveByUserId(userId);
    }

    @Test
    void shouldCancelSubscriptionSuccessfully() {
        when(subscriptionService.cancel(userId, subscriptionId)).thenReturn(subscriptionResponse);

        ResponseEntity<SubscriptionResponse> response = subscriptionController.cancel(userId, subscriptionId);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(subscriptionId, response.getBody().getId());
        verify(subscriptionService, times(1)).cancel(userId, subscriptionId);
    }
}


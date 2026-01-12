package br.com.assinaturas.controller;

import br.com.assinaturas.dto.request.CreateSubscriptionRequest;
import br.com.assinaturas.dto.response.SubscriptionResponse;
import br.com.assinaturas.service.SubscriptionService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/users/{userId}/subscriptions")
@RequiredArgsConstructor
@Tag(name = "Assinaturas")
@SecurityRequirement(name = "bearerAuth")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    @PostMapping
    @PreAuthorize("hasAuthority('SCOPE_write:subscriptions')")
    public ResponseEntity<SubscriptionResponse> create(
            @PathVariable UUID userId,
            @Valid @RequestBody CreateSubscriptionRequest request) {
        SubscriptionResponse response = subscriptionService.create(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/active")
    @PreAuthorize("hasAuthority('SCOPE_read:subscriptions')")
    public ResponseEntity<SubscriptionResponse> findActive(@PathVariable UUID userId) {
        SubscriptionResponse response = subscriptionService.findActiveByUserId(userId);
        if (response == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{subscriptionId}/cancel")
    @PreAuthorize("hasAuthority('SCOPE_write:subscriptions')")
    public ResponseEntity<SubscriptionResponse> cancel(
            @PathVariable UUID userId,
            @PathVariable UUID subscriptionId) {
        SubscriptionResponse response = subscriptionService.cancel(userId, subscriptionId);
        return ResponseEntity.ok(response);
    }
}


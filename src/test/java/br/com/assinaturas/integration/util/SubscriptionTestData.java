package br.com.assinaturas.integration.util;

import br.com.assinaturas.dto.request.CreateSubscriptionRequest;
import br.com.assinaturas.dto.request.CreateUserRequest;
import br.com.assinaturas.entity.Plan;

import java.time.LocalDate;
import java.util.UUID;

public class SubscriptionTestData {

    public static CreateUserRequest createUserRequest(String name, String email) {
        return CreateUserRequest.builder()
            .name(name)
            .email(email)
            .build();
    }

    public static CreateUserRequest createUserRequest() {
        return createUserRequest("Test User", "test" + UUID.randomUUID() + "@example.com");
    }

    public static CreateSubscriptionRequest createSubscriptionRequest(Plan plan, LocalDate startDate) {
        return CreateSubscriptionRequest.builder()
            .plan(plan)
            .startDate(startDate)
            .build();
    }

    public static CreateSubscriptionRequest createSubscriptionRequest(Plan plan) {
        return createSubscriptionRequest(plan, LocalDate.now());
    }

    public static CreateSubscriptionRequest createSubscriptionRequestWithExpirationToday() {
        return createSubscriptionRequest(Plan.BASIC, LocalDate.now().minusMonths(1));
    }
}


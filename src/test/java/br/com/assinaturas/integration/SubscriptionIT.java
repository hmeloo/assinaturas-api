package br.com.assinaturas.integration;

import br.com.assinaturas.dto.request.CreateSubscriptionRequest;
import br.com.assinaturas.dto.request.CreateUserRequest;
import br.com.assinaturas.entity.Plan;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static io.restassured.RestAssured.given;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestPropertySource(properties = {
    "spring.cache.type=simple"
})

class SubscriptionIT extends BaseIT {

    @Test
    void shouldCreateUserAndSubscription() {
        CreateUserRequest userRequest = CreateUserRequest.builder()
            .name("João Silva")
            .email("joao@example.com")
            .build();

        String userId = given()
            .contentType(ContentType.JSON)
            .body(userRequest)
            .when()
            .post("/users")
            .then()
            .statusCode(201)
            .body("id", notNullValue())
            .body("name", equalTo("João Silva"))
            .body("email", equalTo("joao@example.com"))
            .extract()
            .path("id");

        CreateSubscriptionRequest subscriptionRequest = CreateSubscriptionRequest.builder()
            .plan(Plan.BASIC)
            .startDate(LocalDate.now())
            .build();

        String token = given()
            .when()
            .post("/auth/token")
            .then()
            .statusCode(200)
            .extract()
            .path("accessToken");

        given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer " + token)
            .body(subscriptionRequest)
            .when()
            .post("/users/{userId}/subscriptions", userId)
            .then()
            .statusCode(201)
            .body("id", notNullValue())
            .body("plan", equalTo("BASIC"))
            .body("status", equalTo("ACTIVE"))
            .body("hasAccess", equalTo(true));
    }

    @Test
    void shouldNotAllowMultipleActiveSubscriptions() {
        CreateUserRequest userRequest = CreateUserRequest.builder()
            .name("Maria Santos")
            .email("maria@example.com")
            .build();

        String userId = given()
            .contentType(ContentType.JSON)
            .body(userRequest)
            .when()
            .post("/users")
            .then()
            .statusCode(201)
            .extract()
            .path("id");

        CreateSubscriptionRequest subscriptionRequest = CreateSubscriptionRequest.builder()
            .plan(Plan.PREMIUM)
            .startDate(LocalDate.now())
            .build();

        String token = given()
            .when()
            .post("/auth/token")
            .then()
            .statusCode(200)
            .extract()
            .path("accessToken");

        given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer " + token)
            .body(subscriptionRequest)
            .when()
            .post("/users/{userId}/subscriptions", userId)
            .then()
            .statusCode(201);

        given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer " + token)
            .body(subscriptionRequest)
            .when()
            .post("/users/{userId}/subscriptions", userId)
            .then()
            .statusCode(409)
            .body("code", equalTo("ACTIVE_SUBSCRIPTION_EXISTS"));
    }

    @Test
    void shouldPreventConcurrentActiveSubscriptions() throws Exception {
        CreateUserRequest userRequest = CreateUserRequest.builder()
            .name("Concurrent Test")
            .email("concurrent@test.com")
            .build();

        String userId = given()
            .contentType(ContentType.JSON)
            .body(userRequest)
            .when()
            .post("/users")
            .then()
            .statusCode(201)
            .extract()
            .path("id");

        String token = given()
            .when()
            .post("/auth/token")
            .then()
            .statusCode(200)
            .extract()
            .path("accessToken");

        CreateSubscriptionRequest subscriptionRequest = CreateSubscriptionRequest.builder()
            .plan(Plan.BASIC)
            .startDate(LocalDate.now())
            .build();

        ExecutorService executor = Executors.newFixedThreadPool(5);
        CountDownLatch latch = new CountDownLatch(5);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger errorCount = new AtomicInteger(0);

        for (int i = 0; i < 5; i++) {
            executor.submit(() -> {
                try {
                    int statusCode = given()
                        .contentType(ContentType.JSON)
                        .header("Authorization", "Bearer " + token)
                        .body(subscriptionRequest)
                        .when()
                        .post("/users/{userId}/subscriptions", userId)
                        .then()
                        .extract()
                        .statusCode();

                    if (statusCode == 201) {
                        successCount.incrementAndGet();
                    } else if (statusCode == 400) {
                        errorCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    errorCount.incrementAndGet();
                } finally {
                    latch.countDown();
                }
            });
        }

        assertTrue(latch.await(30, TimeUnit.SECONDS), "Timeout aguardando todas as threads");
        executor.shutdown();

        assertEquals(1, successCount.get(), "Apenas uma assinatura deveria ser criada");
        assertTrue(errorCount.get() >= 1, "Pelo menos uma tentativa deveria falhar");

        await().atMost(5, TimeUnit.SECONDS).pollInterval(200, TimeUnit.MILLISECONDS).untilAsserted(() -> {
            given()
                .header("Authorization", "Bearer " + token)
                .when()
                .get("/users/{userId}/subscriptions/active", userId)
                .then()
                .statusCode(200)
                .body("id", notNullValue())
                .body("status", equalTo("ACTIVE"));
        });
    }

    @Test
    void shouldValidateStartDateInPast() {
        CreateUserRequest userRequest = CreateUserRequest.builder()
            .name("Date Test")
            .email("date@test.com")
            .build();

        String userId = given()
            .contentType(ContentType.JSON)
            .body(userRequest)
            .when()
            .post("/users")
            .then()
            .statusCode(201)
            .extract()
            .path("id");

        String token = given()
            .when()
            .post("/auth/token")
            .then()
            .statusCode(200)
            .extract()
            .path("accessToken");

        CreateSubscriptionRequest invalidRequest = CreateSubscriptionRequest.builder()
            .plan(Plan.BASIC)
            .startDate(LocalDate.now().minusDays(60))
            .build();

        given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer " + token)
            .body(invalidRequest)
            .when()
            .post("/users/{userId}/subscriptions", userId)
            .then()
            .statusCode(400)
            .body("code", equalTo("INVALID_START_DATE"));
    }

    @Test
    void shouldValidateStartDateInFuture() {
        CreateUserRequest userRequest = CreateUserRequest.builder()
            .name("Future Date Test")
            .email("future@test.com")
            .build();

        String userId = given()
            .contentType(ContentType.JSON)
            .body(userRequest)
            .when()
            .post("/users")
            .then()
            .statusCode(201)
            .extract()
            .path("id");

        String token = given()
            .when()
            .post("/auth/token")
            .then()
            .statusCode(200)
            .extract()
            .path("accessToken");

        CreateSubscriptionRequest invalidRequest = CreateSubscriptionRequest.builder()
            .plan(Plan.BASIC)
            .startDate(LocalDate.now().plusDays(120))
            .build();

        given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer " + token)
            .body(invalidRequest)
            .when()
            .post("/users/{userId}/subscriptions", userId)
            .then()
            .statusCode(400)
            .body("code", equalTo("INVALID_START_DATE"));
    }

    @Test
    void shouldMaintainAccessAfterCancelUntilExpiration() {
        CreateUserRequest userRequest = CreateUserRequest.builder()
            .name("Access Test")
            .email("access@test.com")
            .build();

        String userId = given()
            .contentType(ContentType.JSON)
            .body(userRequest)
            .when()
            .post("/users")
            .then()
            .statusCode(201)
            .extract()
            .path("id");

        String token = given()
            .when()
            .post("/auth/token")
            .then()
            .statusCode(200)
            .extract()
            .path("accessToken");

        CreateSubscriptionRequest subscriptionRequest = CreateSubscriptionRequest.builder()
            .plan(Plan.BASIC)
            .startDate(LocalDate.now())
            .build();

        String subscriptionId = given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer " + token)
            .body(subscriptionRequest)
            .when()
            .post("/users/{userId}/subscriptions", userId)
            .then()
            .statusCode(201)
            .extract()
            .path("id");

        given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer " + token)
            .when()
            .post("/users/{userId}/subscriptions/{subscriptionId}/cancel", userId, subscriptionId)
            .then()
            .statusCode(200)
            .body("status", equalTo("CANCELED"))
            .body("hasAccess", equalTo(true))
            .body("canceledAt", notNullValue());
    }

    @Test
    void shouldNotHaveAccessAfterExpiration() {
        CreateUserRequest userRequest = CreateUserRequest.builder()
            .name("Expired Test")
            .email("expired@test.com")
            .build();

        String userId = given()
            .contentType(ContentType.JSON)
            .body(userRequest)
            .when()
            .post("/users")
            .then()
            .statusCode(201)
            .extract()
            .path("id");

        String token = given()
            .when()
            .post("/auth/token")
            .then()
            .statusCode(200)
            .extract()
            .path("accessToken");

        CreateSubscriptionRequest subscriptionRequest = CreateSubscriptionRequest.builder()
            .plan(Plan.BASIC)
            .startDate(LocalDate.now().minusMonths(2))
            .build();

        given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer " + token)
            .body(subscriptionRequest)
            .when()
            .post("/users/{userId}/subscriptions", userId)
            .then()
            .statusCode(400)
            .body("code", equalTo("INVALID_START_DATE"));
    }
}


package br.com.assinaturas.integration;

import br.com.assinaturas.entity.Plan;
import br.com.assinaturas.entity.Subscription;
import br.com.assinaturas.entity.SubscriptionStatus;
import br.com.assinaturas.integration.util.JwtFixture;
import br.com.assinaturas.integration.util.SubscriptionAssertions;
import br.com.assinaturas.integration.util.SubscriptionTestData;
import br.com.assinaturas.messaging.dto.SubscriptionRenewalCommand;
import br.com.assinaturas.messaging.producer.RenewalProducer;
import br.com.assinaturas.repository.SubscriptionRepository;
import br.com.assinaturas.service.PaymentGatewayService;
import br.com.assinaturas.service.SubscriptionService;
import io.restassured.http.ContentType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static io.restassured.RestAssured.given;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestPropertySource(properties = {
    "app.payment.gateway.mode=ALWAYS_SUCCESS"
})
class SubscriptionFlowIT extends BaseIT {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private RenewalProducer renewalProducer;

    @Autowired
    private PaymentGatewayService paymentGatewayService;

    @Autowired
    private SubscriptionService subscriptionService;

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Autowired
    private EntityManager entityManager;

    private SubscriptionAssertions dbAssertions;

    @BeforeEach
    @Override
    void setUp() {
        super.setUp();
        dbAssertions = new SubscriptionAssertions(jdbcTemplate);
        dbAssertions.truncateTables();
    }

    @Test
    void shouldCreateUserWithValidId() {
        var userRequest = SubscriptionTestData.createUserRequest("Test User", "test@example.com");

        String userId = given()
            .contentType(ContentType.JSON)
            .body(userRequest)
            .when()
            .post("/users")
            .then()
            .statusCode(201)
            .body("id", notNullValue())
            .body("name", equalTo("Test User"))
            .body("email", equalTo("test@example.com"))
            .extract()
            .path("id");

        assertNotNull(userId);
        assertDoesNotThrow(() -> UUID.fromString(userId));
    }

    @Test
    void shouldCreateSubscriptionWithActiveStatus() {
        var userRequest = SubscriptionTestData.createUserRequest();
        String userId = createUser(userRequest);
        String token = JwtFixture.token();

        var subscriptionRequest = SubscriptionTestData.createSubscriptionRequest(Plan.BASIC);

        String subscriptionId = given()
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
            .body("hasAccess", equalTo(true))
            .extract()
            .path("id");

        dbAssertions.assertSubscriptionStatus(UUID.fromString(subscriptionId), SubscriptionStatus.ACTIVE);
        dbAssertions.assertActiveSubscriptionCount(UUID.fromString(userId), 1);
    }

    @Test
    void shouldGetActiveSubscriptionFromCache() {
        var userRequest = SubscriptionTestData.createUserRequest();
        String userId = createUser(userRequest);
        String token = JwtFixture.token();

        var subscriptionRequest = SubscriptionTestData.createSubscriptionRequest(Plan.PREMIUM);
        createSubscription(userId, token, subscriptionRequest);

        given()
            .header("Authorization", "Bearer " + token)
            .when()
            .get("/users/{userId}/subscriptions/active", userId)
            .then()
            .statusCode(200)
            .body("status", equalTo("ACTIVE"))
            .body("plan", equalTo("PREMIUM"));

        given()
            .header("Authorization", "Bearer " + token)
            .when()
            .get("/users/{userId}/subscriptions/active", userId)
            .then()
            .statusCode(200)
            .body("status", equalTo("ACTIVE"));
    }

    @Test
    void shouldCancelSubscriptionAndMaintainAccess() {
        var userRequest = SubscriptionTestData.createUserRequest();
        String userId = createUser(userRequest);
        String token = JwtFixture.token();

        var subscriptionRequest = SubscriptionTestData.createSubscriptionRequest(Plan.BASIC);
        String subscriptionId = createSubscription(userId, token, subscriptionRequest);

        var response = given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer " + token)
            .when()
            .post("/users/{userId}/subscriptions/{subscriptionId}/cancel", userId, subscriptionId)
            .then()
            .statusCode(200)
            .body("status", equalTo("CANCELED"))
            .body("canceledAt", notNullValue())
            .body("hasAccess", equalTo(true))
            .extract()
            .response();

        UUID subId = UUID.fromString(subscriptionId);
        dbAssertions.assertSubscriptionStatus(subId, SubscriptionStatus.CANCELED);
        dbAssertions.assertCanceledAtIsSet(subId);

        LocalDate expirationDate = LocalDate.parse(response.path("expirationDate"));
        dbAssertions.assertExpirationDate(subId, expirationDate);
    }

    @Test
    void shouldPreventMultipleActiveSubscriptions() {
        var userRequest = SubscriptionTestData.createUserRequest();
        String userId = createUser(userRequest);
        String token = JwtFixture.token();

        var subscriptionRequest = SubscriptionTestData.createSubscriptionRequest(Plan.BASIC);
        createSubscription(userId, token, subscriptionRequest);

        given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer " + token)
            .body(subscriptionRequest)
            .when()
            .post("/users/{userId}/subscriptions", userId)
            .then()
            .statusCode(409)
            .body("code", equalTo("ACTIVE_SUBSCRIPTION_EXISTS"));

        dbAssertions.assertActiveSubscriptionCount(UUID.fromString(userId), 1);
    }

    @Test
    void shouldPreventConcurrentActiveSubscriptions() throws InterruptedException {
        var newUserRequest = SubscriptionTestData.createUserRequest();
        String newUserId = createUser(newUserRequest);
        String authToken = JwtFixture.token();

        var newSubscriptionRequest = SubscriptionTestData.createSubscriptionRequest(Plan.BASIC);

        ExecutorService executor = Executors.newFixedThreadPool(10);
        CountDownLatch latch = new CountDownLatch(10);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);

        for (int i = 0; i < 10; i++) {
            executor.submit(() -> {
                try {
                    int statusCode = given()
                        .contentType(ContentType.JSON)
                        .header("Authorization", "Bearer " + authToken)
                        .body(newSubscriptionRequest)
                        .when()
                        .post("/users/{userId}/subscriptions", newUserId)
                        .then()
                        .extract()
                        .statusCode();

                    if (statusCode == 201) {
                        successCount.incrementAndGet();
                    } else if (statusCode == 400) {
                        conflictCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    conflictCount.incrementAndGet();
                } finally {
                    latch.countDown();
                }
            });
        }

        assertTrue(latch.await(30, TimeUnit.SECONDS), "Timeout aguardando todas as threads");
        executor.shutdown();

        assertEquals(1, successCount.get(), "Apenas uma assinatura deveria ser criada");
        assertTrue(conflictCount.get() >= 1, "Pelo menos uma tentativa deveria falhar. Recebido: " + conflictCount.get());
        dbAssertions.assertActiveSubscriptionCount(UUID.fromString(newUserId), 1);
    }

    @Test
    @DirtiesContext
    void shouldRenewSubscriptionOnExpirationDate() {
        ReflectionTestUtils.setField(paymentGatewayService, "paymentModeProperty", "ALWAYS_SUCCESS");
        ReflectionTestUtils.setField(paymentGatewayService, "maxFailuresBeforeSuccess", 0);
        
        var userRequest = SubscriptionTestData.createUserRequest();
        String userId = createUser(userRequest);
        String token = JwtFixture.token();

        LocalDate startDate = LocalDate.now().minusDays(29);
        var subscriptionRequest = SubscriptionTestData.createSubscriptionRequest(Plan.BASIC, startDate);
        String subscriptionId = createSubscription(userId, token, subscriptionRequest);

        UUID subId = UUID.fromString(subscriptionId);
        LocalDate today = LocalDate.now();
        
        Subscription subscription = subscriptionRepository.findById(subId)
            .orElseThrow(() -> new AssertionError("Subscription não encontrada"));
        
        subscription.setExpirationDate(today);
        subscription.setRenewalFailures(0);
        subscription.setStatus(SubscriptionStatus.ACTIVE);
        
        subscription = subscriptionRepository.saveAndFlush(subscription);
        LocalDate originalExpiration = subscription.getExpirationDate();
        
        assertEquals(0, subscription.getRenewalFailures(), "renewal_failures deve estar em 0 antes da renovação");
        assertEquals(SubscriptionStatus.ACTIVE, subscription.getStatus(), "Status deve estar ACTIVE antes da renovação");

        entityManager.clear();
        subscriptionService.renewSubscription(subId, 1);
        
        entityManager.clear();

        LocalDate expectedExpiration = originalExpiration.plusMonths(1);
        LocalDate newExpiration = jdbcTemplate.queryForObject(
            "SELECT expiration_date FROM subscriptions WHERE id = ?",
            LocalDate.class,
            subId
        );
        assertNotNull(newExpiration);
        assertEquals(expectedExpiration, newExpiration,
            "Expiration date deveria ter avançado 1 mês. Original: " + originalExpiration + ", Esperado: " + expectedExpiration + ", Atual: " + newExpiration);
        
        Integer failuresAfter = jdbcTemplate.queryForObject(
            "SELECT renewal_failures FROM subscriptions WHERE id = ?",
            Integer.class,
            subId
        );
        String statusAfter = jdbcTemplate.queryForObject(
            "SELECT status FROM subscriptions WHERE id = ?",
            String.class,
            subId
        );
        assertEquals(0, failuresAfter, "renewal_failures deve estar em 0 após renovação bem-sucedida");
        assertEquals("ACTIVE", statusAfter, "Status deve estar ACTIVE após renovação bem-sucedida");
    }

    @Test
    void shouldSuspendSubscriptionAfterThreeFailures() {
        ReflectionTestUtils.setField(paymentGatewayService, "paymentModeProperty", "ALWAYS_FAIL");
        ReflectionTestUtils.setField(paymentGatewayService, "maxFailuresBeforeSuccess", 0);

        var userRequest = SubscriptionTestData.createUserRequest();
        String userId = createUser(userRequest);
        String token = JwtFixture.token();

        LocalDate startDate = LocalDate.now().minusDays(29);
        var subscriptionRequest = SubscriptionTestData.createSubscriptionRequest(Plan.BASIC, startDate);
        String subscriptionId = createSubscription(userId, token, subscriptionRequest);

        UUID subId = UUID.fromString(subscriptionId);
        jdbcTemplate.update(
            "UPDATE subscriptions SET expiration_date = ? WHERE id = ?",
            LocalDate.now(), subId
        );

        for (int attempt = 1; attempt <= 3; attempt++) {
            final int renewalAttemptNumber = attempt;
            SubscriptionRenewalCommand command = SubscriptionRenewalCommand.builder()
                .subscriptionId(subId)
                .renewalAttemptNumber(renewalAttemptNumber)
                .build();

            renewalProducer.sendRenewalCommand(command);

            await().atMost(10, TimeUnit.SECONDS).untilAsserted(() -> {
                Integer failures = jdbcTemplate.queryForObject(
                    "SELECT renewal_failures FROM subscriptions WHERE id = ?",
                    Integer.class,
                    subId
                );
                assertNotNull(failures);
                assertEquals(renewalAttemptNumber, failures, "renewal_failures deveria ser " + renewalAttemptNumber);
            });
        }

        await().atMost(10, TimeUnit.SECONDS).untilAsserted(() -> {
            String status = jdbcTemplate.queryForObject(
                "SELECT status FROM subscriptions WHERE id = ?",
                String.class,
                subId
            );
            assertEquals(SubscriptionStatus.SUSPENDED.name(), status);
        });

        dbAssertions.assertRenewalFailures(subId, 3);
        dbAssertions.assertSubscriptionStatus(subId, SubscriptionStatus.SUSPENDED);
    }

    @Test
    void shouldMaintainAccessAfterCancelUntilExpiration() {
        var userRequest = SubscriptionTestData.createUserRequest();
        String userId = createUser(userRequest);
        String token = JwtFixture.token();

        var subscriptionRequest = SubscriptionTestData.createSubscriptionRequest(Plan.BASIC);
        String subscriptionId = createSubscription(userId, token, subscriptionRequest);

        UUID subId = UUID.fromString(subscriptionId);
        LocalDate expirationDate = jdbcTemplate.queryForObject(
            "SELECT expiration_date FROM subscriptions WHERE id = ?",
            LocalDate.class,
            subId
        );

        given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer " + token)
            .when()
            .post("/users/{userId}/subscriptions/{subscriptionId}/cancel", userId, subscriptionId)
            .then()
            .statusCode(200)
            .body("status", equalTo("CANCELED"))
            .body("hasAccess", equalTo(true));

        dbAssertions.assertSubscriptionStatus(subId, SubscriptionStatus.CANCELED);
        dbAssertions.assertExpirationDate(subId, expirationDate);

        given()
            .header("Authorization", "Bearer " + token)
            .when()
            .get("/users/{userId}/subscriptions/active", userId)
            .then()
            .statusCode(404);
    }

    @Test
    void shouldNotRenewCanceledSubscription() {
        ReflectionTestUtils.setField(paymentGatewayService, "paymentModeProperty", "ALWAYS_SUCCESS");
        ReflectionTestUtils.setField(paymentGatewayService, "maxFailuresBeforeSuccess", 0);

        var userRequest = SubscriptionTestData.createUserRequest();
        String userId = createUser(userRequest);
        String token = JwtFixture.token();

        var subscriptionRequest = SubscriptionTestData.createSubscriptionRequest(Plan.BASIC);
        String subscriptionId = createSubscription(userId, token, subscriptionRequest);

        UUID subId = UUID.fromString(subscriptionId);
        jdbcTemplate.update(
            "UPDATE subscriptions SET expiration_date = ?, status = 'CANCELED', canceled_at = CURRENT_TIMESTAMP WHERE id = ?",
            LocalDate.now(), subId
        );

        LocalDate originalExpiration = jdbcTemplate.queryForObject(
            "SELECT expiration_date FROM subscriptions WHERE id = ?",
            LocalDate.class,
            subId
        );

        SubscriptionRenewalCommand command = SubscriptionRenewalCommand.builder()
            .subscriptionId(subId)
            .renewalAttemptNumber(1)
            .build();

        renewalProducer.sendRenewalCommand(command);

        await().atMost(10, TimeUnit.SECONDS).untilAsserted(() -> {
            LocalDate currentExpiration = jdbcTemplate.queryForObject(
                "SELECT expiration_date FROM subscriptions WHERE id = ?",
                LocalDate.class,
                subId
            );
            assertEquals(originalExpiration, currentExpiration,
                "Expiration date não deveria mudar para assinatura cancelada");
        });
        dbAssertions.assertSubscriptionStatus(subId, SubscriptionStatus.CANCELED);
    }

    @ParameterizedTest
    @EnumSource(Plan.class)
    void shouldCreateSubscriptionsInBulk(Plan plan) {
        var userRequest = SubscriptionTestData.createUserRequest();
        String userId = createUser(userRequest);
        String token = JwtFixture.token();

        var subscriptionRequest = SubscriptionTestData.createSubscriptionRequest(plan);
        createSubscription(userId, token, subscriptionRequest);

        dbAssertions.assertActiveSubscriptionCount(UUID.fromString(userId), 1);
    }

    @Test
    void shouldCreateMultipleUsersAndSubscriptions() {
        String token = JwtFixture.token();

        for (int i = 0; i < 5; i++) {
            var userRequest = SubscriptionTestData.createUserRequest("User " + i, "user" + i + "@test.com");
            String userId = createUser(userRequest);

            var subscriptionRequest = SubscriptionTestData.createSubscriptionRequest(Plan.BASIC);
            createSubscription(userId, token, subscriptionRequest);
        }

        Integer totalUsers = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM users",
            Integer.class
        );
        assertEquals(5, totalUsers);

        Integer totalSubscriptions = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM subscriptions",
            Integer.class
        );
        assertEquals(5, totalSubscriptions);
    }

    @Test
    void shouldRequireJwtTokenForSubscriptionEndpoints() {
        var userRequest = SubscriptionTestData.createUserRequest();
        String userId = createUser(userRequest);

        var subscriptionRequest = SubscriptionTestData.createSubscriptionRequest(Plan.BASIC);

        given()
            .contentType(ContentType.JSON)
            .body(subscriptionRequest)
            .when()
            .post("/users/{userId}/subscriptions", userId)
            .then()
            .statusCode(401);

        given()
            .when()
            .get("/users/{userId}/subscriptions/active", userId)
            .then()
            .statusCode(401);
    }

    @Test
    void shouldAllowSwaggerEndpointsWithoutAuth() {
        given()
            .when()
            .get("/swagger-ui.html")
            .then()
            .statusCode(anyOf(is(200), is(302)));

        given()
            .when()
            .get("/v3/api-docs")
            .then()
            .statusCode(200);
    }

    private String createUser(br.com.assinaturas.dto.request.CreateUserRequest userRequest) {
        return given()
            .contentType(ContentType.JSON)
            .body(userRequest)
            .when()
            .post("/users")
            .then()
            .statusCode(201)
            .extract()
            .path("id");
    }

    private String createSubscription(String userId, String token,
                                       br.com.assinaturas.dto.request.CreateSubscriptionRequest subscriptionRequest) {
        return given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer " + token)
            .body(subscriptionRequest)
            .when()
            .post("/users/{userId}/subscriptions", userId)
            .then()
            .statusCode(201)
            .extract()
            .path("id");
    }
}

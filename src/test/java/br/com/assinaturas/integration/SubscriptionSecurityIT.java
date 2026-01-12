package br.com.assinaturas.integration;

import br.com.assinaturas.entity.Plan;
import br.com.assinaturas.entity.SubscriptionStatus;
import br.com.assinaturas.integration.util.JwtFixture;
import br.com.assinaturas.integration.util.SubscriptionAssertions;
import br.com.assinaturas.integration.util.SubscriptionTestData;
import br.com.assinaturas.service.JwtIssuerService;
import br.com.assinaturas.service.PaymentGatewayService;
import br.com.assinaturas.service.SubscriptionService;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;

import java.security.interfaces.RSAPrivateKey;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@TestPropertySource(properties = {
    "app.payment.gateway.mode=ALWAYS_SUCCESS"
})
class SubscriptionSecurityIT extends BaseIT {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PaymentGatewayService paymentGatewayService;

    @Autowired
    private SubscriptionService subscriptionService;

    @Autowired
    private JwtIssuerService jwtIssuerService;

    @Autowired
    private CacheManager cacheManager;

    private SubscriptionAssertions dbAssertions;
    private RSAPrivateKey privateKey;

    @BeforeEach
    @Override
    void setUp() {
        super.setUp();
        dbAssertions = new SubscriptionAssertions(jdbcTemplate);
        dbAssertions.truncateTables();
        
        ReflectionTestUtils.setField(paymentGatewayService, "paymentModeProperty", "ALWAYS_SUCCESS");
        ReflectionTestUtils.setField(paymentGatewayService, "maxFailuresBeforeSuccess", 0);
        
        try {
            jwtIssuerService.generateToken();
            Object key = ReflectionTestUtils.getField(jwtIssuerService, "privateKey");
            privateKey = key instanceof RSAPrivateKey rsaKey ? rsaKey : null;
        } catch (Exception e) {
            privateKey = null;
        }
    }

    @Test
    void shouldReturn403WhenTokenMissingWriteScope() throws Exception {
        var userRequest = SubscriptionTestData.createUserRequest();
        String userId = createUser(userRequest);
        
        String tokenWithoutWriteScope = generateTokenWithScopes("read:users read:subscriptions");
        
        var subscriptionRequest = SubscriptionTestData.createSubscriptionRequest(Plan.BASIC);

        given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer " + tokenWithoutWriteScope)
            .body(subscriptionRequest)
            .when()
            .post("/users/{userId}/subscriptions", userId)
            .then()
            .statusCode(403);
    }

    @Test
    void shouldReturn403WhenTokenMissingReadScope() throws Exception {
        var userRequest = SubscriptionTestData.createUserRequest();
        String userId = createUser(userRequest);
        String token = JwtFixture.token();
        
        var subscriptionRequest = SubscriptionTestData.createSubscriptionRequest(Plan.BASIC);
        createSubscription(userId, token, subscriptionRequest);
        
        String tokenWithoutReadScope = generateTokenWithScopes("read:users write:subscriptions");

        given()
            .header("Authorization", "Bearer " + tokenWithoutReadScope)
            .when()
            .get("/users/{userId}/subscriptions/active", userId)
            .then()
            .statusCode(403);
    }

    @Test
    void shouldReturn403WhenTokenHasNoScopes() throws Exception {
        var userRequest = SubscriptionTestData.createUserRequest();
        String userId = createUser(userRequest);
        
        String tokenWithoutScopes = generateTokenWithScopes("");

        var subscriptionRequest = SubscriptionTestData.createSubscriptionRequest(Plan.BASIC);

        given()
            .contentType(ContentType.JSON)
            .header("Authorization", "Bearer " + tokenWithoutScopes)
            .body(subscriptionRequest)
            .when()
            .post("/users/{userId}/subscriptions", userId)
            .then()
            .statusCode(403);
    }

    @Test
    void shouldHandleCorsPreflightRequest() {
        String origin = "http://localhost:3000";
        given()
            .header("Origin", origin)
            .header("Access-Control-Request-Method", "POST")
            .header("Access-Control-Request-Headers", "Authorization,Content-Type")
            .when()
            .options("/users/{userId}/subscriptions", UUID.randomUUID())
            .then()
            .statusCode(200)
            .header("Access-Control-Allow-Origin", origin)
            .header("Access-Control-Allow-Methods", containsString("POST"))
            .header("Access-Control-Allow-Headers", containsString("Authorization"));
    }

    @Test
    void shouldRejectCorsPreflightFromUnauthorizedOrigin() {
        var response = given()
            .header("Origin", "http://evil.com")
            .header("Access-Control-Request-Method", "POST")
            .when()
            .options("/users/{userId}/subscriptions", UUID.randomUUID());
        
        int statusCode = response.getStatusCode();
        assertTrue(statusCode == 200 || statusCode == 403, 
            "OPTIONS deve retornar 200 ou 403 para origin não autorizado");
        
        if (statusCode == 200) {
            response.then()
                .header("Access-Control-Allow-Origin", nullValue());
        }
    }

    @Test
    void shouldCacheActiveSubscriptionAndInvalidateOnCancel() {
        var userRequest = SubscriptionTestData.createUserRequest();
        String userId = createUser(userRequest);
        String token = JwtFixture.token();
        
        var subscriptionRequest = SubscriptionTestData.createSubscriptionRequest(Plan.PREMIUM);
        String subscriptionId = createSubscription(userId, token, subscriptionRequest);
        
        given()
            .header("Authorization", "Bearer " + token)
            .when()
            .get("/users/{userId}/subscriptions/active", userId)
            .then()
            .statusCode(200)
            .body("id", equalTo(subscriptionId))
            .body("plan", equalTo("PREMIUM"));
        
        var cache = cacheManager.getCache("activeSubscription");
        assertNotNull(cache);
        assertNotNull(cache.get("active:" + userId), "Cache deve estar populado");
        
        given()
            .header("Authorization", "Bearer " + token)
            .when()
            .post("/users/{userId}/subscriptions/{subscriptionId}/cancel", userId, subscriptionId)
            .then()
            .statusCode(200);
        
        assertNull(cache.get("active:" + userId), "Cache deve estar invalidado após cancelamento");
        
        given()
            .header("Authorization", "Bearer " + token)
            .when()
            .get("/users/{userId}/subscriptions/active", userId)
            .then()
            .statusCode(404);
    }

    @Test
    void shouldInvalidateCacheOnNewSubscription() {
        var userRequest = SubscriptionTestData.createUserRequest();
        String userId = createUser(userRequest);
        String token = JwtFixture.token();
        
        var subscriptionRequest1 = SubscriptionTestData.createSubscriptionRequest(Plan.BASIC);
        String subscriptionId1 = createSubscription(userId, token, subscriptionRequest1);
        
        given()
            .header("Authorization", "Bearer " + token)
            .when()
            .get("/users/{userId}/subscriptions/active", userId)
            .then()
            .statusCode(200)
            .body("id", equalTo(subscriptionId1));
        
        given()
            .header("Authorization", "Bearer " + token)
            .when()
            .post("/users/{userId}/subscriptions/{subscriptionId}/cancel", userId, subscriptionId1)
            .then()
            .statusCode(200);
        
        var subscriptionRequest2 = SubscriptionTestData.createSubscriptionRequest(Plan.PREMIUM);
        String subscriptionId2 = createSubscription(userId, token, subscriptionRequest2);
        
        given()
            .header("Authorization", "Bearer " + token)
            .when()
            .get("/users/{userId}/subscriptions/active", userId)
            .then()
            .statusCode(200)
            .body("id", equalTo(subscriptionId2))
            .body("plan", equalTo("PREMIUM"));
    }

    @Test
    @DirtiesContext
    void shouldFailFirstTwoAttemptsThenSucceed() {
        ReflectionTestUtils.setField(paymentGatewayService, "paymentModeProperty", "FAIL_THEN_SUCCEED");
        ReflectionTestUtils.setField(paymentGatewayService, "maxFailuresBeforeSuccess", 2);
        
        var newUserRequest = SubscriptionTestData.createUserRequest();
        String newUserId = createUser(newUserRequest);
        String authToken = JwtFixture.token();
        
        var newSubscriptionRequest = SubscriptionTestData.createSubscriptionRequest(Plan.BASIC, LocalDate.now().minusDays(29));
        String subscriptionId = createSubscription(newUserId, authToken, newSubscriptionRequest);
        UUID subId = UUID.fromString(subscriptionId);
        
        subscriptionService.renewSubscription(subId, 1);
        
        dbAssertions.assertRenewalFailures(subId, 1);
        dbAssertions.assertSubscriptionStatus(subId, SubscriptionStatus.ACTIVE);
        
        subscriptionService.renewSubscription(subId, 2);
        
        dbAssertions.assertRenewalFailures(subId, 2);
        dbAssertions.assertSubscriptionStatus(subId, SubscriptionStatus.ACTIVE);
        
        subscriptionService.renewSubscription(subId, 3);
        
        dbAssertions.assertRenewalFailures(subId, 0);
        dbAssertions.assertSubscriptionStatus(subId, SubscriptionStatus.ACTIVE);
        LocalDate expirationDate = jdbcTemplate.queryForObject(
            "SELECT expiration_date FROM subscriptions WHERE id = ?",
            LocalDate.class,
            subId
        );
        assertNotNull(expirationDate);
        assertTrue(expirationDate.isAfter(LocalDate.now()), 
            "Expiration date deve ter avançado após renovação bem-sucedida");
    }

    @Test
    @DirtiesContext
    void shouldSuspendAfterThreeFailures() {
        ReflectionTestUtils.setField(paymentGatewayService, "paymentModeProperty", "ALWAYS_FAIL");
        
        var newUserRequest = SubscriptionTestData.createUserRequest();
        String newUserId = createUser(newUserRequest);
        String authToken = JwtFixture.token();
        
        var newSubscriptionRequest = SubscriptionTestData.createSubscriptionRequest(Plan.BASIC, LocalDate.now().minusDays(29));
        String subscriptionId = createSubscription(newUserId, authToken, newSubscriptionRequest);
        UUID subId = UUID.fromString(subscriptionId);
        
        subscriptionService.renewSubscription(subId, 1);
        dbAssertions.assertRenewalFailures(subId, 1);
        
        subscriptionService.renewSubscription(subId, 2);
        dbAssertions.assertRenewalFailures(subId, 2);
        
        subscriptionService.renewSubscription(subId, 3);
        dbAssertions.assertRenewalFailures(subId, 3);
        dbAssertions.assertSubscriptionStatus(subId, SubscriptionStatus.SUSPENDED);
    }

    @Test
    void shouldHandleConcurrentSubscriptionCreation() throws InterruptedException {
        var newUserRequest = SubscriptionTestData.createUserRequest();
        String newUserId = createUser(newUserRequest);
        String authToken = JwtFixture.token();
        
        int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);
        AtomicInteger errorCount = new AtomicInteger(0);
        
        var newSubscriptionRequest = SubscriptionTestData.createSubscriptionRequest(Plan.BASIC);
        
        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    var response = given()
                        .contentType(ContentType.JSON)
                        .header("Authorization", "Bearer " + authToken)
                        .body(newSubscriptionRequest)
                        .when()
                        .post("/users/{userId}/subscriptions", newUserId);
                    
                    int statusCode = response.getStatusCode();
                    if (statusCode == 201) {
                        successCount.incrementAndGet();
                    } else if (statusCode == 400) {
                        String errorCode = response.path("code");
                        if ("ACTIVE_SUBSCRIPTION_EXISTS".equals(errorCode)) {
                            conflictCount.incrementAndGet();
                        } else {
                            errorCount.incrementAndGet();
                        }
                    } else {
                        errorCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    errorCount.incrementAndGet();
                } finally {
                    latch.countDown();
                }
            });
        }
        
        assertTrue(latch.await(10, TimeUnit.SECONDS), "Todos os threads devem completar");
        executor.shutdown();
        
        assertEquals(1, successCount.get(), "Deve haver exatamente 1 sucesso");
        int totalOtherResults = conflictCount.get() + errorCount.get();
        assertEquals(9, totalOtherResults, 
            "Deve haver 9 resultados que não são sucesso (conflitos ou erros). Conflitos: " + 
            conflictCount.get() + ", Erros: " + errorCount.get());
        
        dbAssertions.assertActiveSubscriptionCount(UUID.fromString(newUserId), 1);
        
        Integer totalActive = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM subscriptions WHERE user_id = ? AND status = ?",
            Integer.class,
            UUID.fromString(newUserId),
            SubscriptionStatus.ACTIVE.name()
        );
        assertEquals(1, totalActive, "Deve haver exatamente 1 assinatura ACTIVE no banco");
    }

    private String generateTokenWithScopes(String scopes) throws Exception {
        if (privateKey == null) {
            return JwtFixture.token();
        }
        
        Instant now = Instant.now();
        Instant expiration = now.plusSeconds(3600);
        String issuerUri = "http://localhost:" + port;
        
        JWTClaimsSet claimsSet = new JWTClaimsSet.Builder()
            .subject("mock-user")
            .issuer(issuerUri)
            .audience(List.of("assinaturas-api"))
            .issueTime(Date.from(now))
            .expirationTime(Date.from(expiration))
            .claim("scope", scopes)
            .claim("roles", List.of("USER"))
            .build();
        
        SignedJWT signedJWT = new SignedJWT(
            new JWSHeader(JWSAlgorithm.RS256),
            claimsSet
        );
        
        RSASSASigner signer = new RSASSASigner(privateKey);
        signedJWT.sign(signer);
        return signedJWT.serialize();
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

package br.com.assinaturas.integration.util;

import br.com.assinaturas.entity.SubscriptionStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

public class SubscriptionAssertions {

    private final JdbcTemplate jdbcTemplate;

    public SubscriptionAssertions(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void assertActiveSubscriptionCount(UUID userId, int expectedCount) {
        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM subscriptions WHERE user_id = ? AND status = ?",
            Integer.class,
            userId,
            SubscriptionStatus.ACTIVE.name()
        );
        assertNotNull(count);
        assertEquals(expectedCount, count);
    }

    public void assertSubscriptionStatus(UUID subscriptionId, SubscriptionStatus expectedStatus) {
        String status = jdbcTemplate.queryForObject(
            "SELECT status FROM subscriptions WHERE id = ?",
            String.class,
            subscriptionId
        );
        assertNotNull(status);
        assertEquals(expectedStatus.name(), status);
    }

    public void assertCanceledAtIsSet(UUID subscriptionId) {
        Instant canceledAt = jdbcTemplate.queryForObject(
            "SELECT canceled_at FROM subscriptions WHERE id = ?",
            Instant.class,
            subscriptionId
        );
        assertNotNull(canceledAt);
    }

    public void assertRenewalFailures(UUID subscriptionId, int expectedFailures) {
        Integer failures = jdbcTemplate.queryForObject(
            "SELECT renewal_failures FROM subscriptions WHERE id = ?",
            Integer.class,
            subscriptionId
        );
        assertNotNull(failures);
        assertEquals(expectedFailures, failures);
    }

    public void assertExpirationDate(UUID subscriptionId, LocalDate expectedDate) {
        LocalDate expirationDate = jdbcTemplate.queryForObject(
            "SELECT expiration_date FROM subscriptions WHERE id = ?",
            LocalDate.class,
            subscriptionId
        );
        assertNotNull(expirationDate);
        assertEquals(expectedDate, expirationDate);
    }

    public void assertExpirationDateAfter(UUID subscriptionId, LocalDate minDate) {
        LocalDate expirationDate = jdbcTemplate.queryForObject(
            "SELECT expiration_date FROM subscriptions WHERE id = ?",
            LocalDate.class,
            subscriptionId
        );
        assertNotNull(expirationDate);
        assertFalse(expirationDate.isBefore(minDate));
    }

    public List<Map<String, Object>> getPaymentAttempts(UUID subscriptionId) {
        return jdbcTemplate.queryForList(
            "SELECT * FROM payment_attempts WHERE subscription_id = ? ORDER BY attempt_number",
            subscriptionId
        );
    }

    public void assertPaymentAttemptsCount(UUID subscriptionId, int expectedCount) {
        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM payment_attempts WHERE subscription_id = ?",
            Integer.class,
            subscriptionId
        );
        assertNotNull(count);
        assertEquals(expectedCount, count);
    }

    public void truncateTables() {
        jdbcTemplate.execute("TRUNCATE TABLE payment_attempts CASCADE");
        jdbcTemplate.execute("TRUNCATE TABLE subscriptions CASCADE");
        jdbcTemplate.execute("TRUNCATE TABLE users CASCADE");
    }
}


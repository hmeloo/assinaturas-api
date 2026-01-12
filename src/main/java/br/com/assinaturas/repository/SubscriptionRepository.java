package br.com.assinaturas.repository;

import br.com.assinaturas.entity.Subscription;
import br.com.assinaturas.entity.SubscriptionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {

    Optional<Subscription> findByUserIdAndStatus(UUID userId, SubscriptionStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Subscription s WHERE s.id = :id AND s.status = :status")
    Optional<Subscription> findByIdAndStatusForUpdate(@Param("id") UUID id, @Param("status") SubscriptionStatus status);

    @Query(value = """
        SELECT s.* FROM subscriptions s
        WHERE s.expiration_date <= :expirationDate
        AND s.status = 'ACTIVE'
        FOR UPDATE SKIP LOCKED
        LIMIT :batchSize
        """, nativeQuery = true)
    List<Subscription> findExpiredActiveSubscriptions(
        @Param("expirationDate") LocalDate expirationDate,
        @Param("batchSize") int batchSize
    );

}


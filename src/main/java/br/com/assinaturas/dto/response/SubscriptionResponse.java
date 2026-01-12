package br.com.assinaturas.dto.response;

import br.com.assinaturas.entity.Plan;
import br.com.assinaturas.entity.SubscriptionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionResponse {

    private UUID id;
    private UUID userId;
    private Plan plan;
    private LocalDate startDate;
    private LocalDate expirationDate;
    private SubscriptionStatus status;
    private Integer renewalFailures;
    private Instant canceledAt;
    private Boolean hasAccess;
    private Instant createdAt;
    private Instant updatedAt;
}


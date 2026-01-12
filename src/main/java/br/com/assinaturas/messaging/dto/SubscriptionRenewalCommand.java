package br.com.assinaturas.messaging.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionRenewalCommand {

    private UUID subscriptionId;
    private Integer renewalAttemptNumber;
}


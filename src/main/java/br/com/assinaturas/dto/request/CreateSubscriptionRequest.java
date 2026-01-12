package br.com.assinaturas.dto.request;

import br.com.assinaturas.entity.Plan;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateSubscriptionRequest {

    @NotNull(message = "Plano é obrigatório")
    private Plan plan;

    @NotNull(message = "Data de início é obrigatória")
    private LocalDate startDate;
}


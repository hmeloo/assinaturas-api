package br.com.assinaturas.repository;

import br.com.assinaturas.entity.Plan;
import br.com.assinaturas.entity.PlanPrice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PlanPriceRepository extends JpaRepository<PlanPrice, UUID> {

    Optional<PlanPrice> findByPlan(Plan plan);
}


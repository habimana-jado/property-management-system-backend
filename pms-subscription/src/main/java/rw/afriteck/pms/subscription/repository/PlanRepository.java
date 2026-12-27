package rw.afriteck.pms.subscription.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import rw.afriteck.pms.subscription.model.Plan;

import java.util.Optional;
import java.util.UUID;

public interface PlanRepository extends JpaRepository<Plan, UUID> {
    Optional<Plan> findByCode(String code);
}

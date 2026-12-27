package rw.afriteck.pms.subscription.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import rw.afriteck.pms.subscription.model.OperatorAudit;

import java.util.List;
import java.util.UUID;

public interface OperatorAuditRepository extends JpaRepository<OperatorAudit, UUID> {
    List<OperatorAudit> findTop100ByOrderByCreatedAtDesc();
    List<OperatorAudit> findTop100ByHotelIdOrderByCreatedAtDesc(UUID hotelId);
}

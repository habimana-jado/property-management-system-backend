package rw.afriteck.pms.pos.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import rw.afriteck.pms.pos.enums.ERegisterSessionStatus;
import rw.afriteck.pms.pos.model.POSRegisterSession;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;
import java.util.UUID;

public interface POSRegisterSessionRepository extends JpaRepository<POSRegisterSession, UUID> {

    Optional<POSRegisterSession> findByTerminalIdAndStatus(UUID terminalId, ERegisterSessionStatus status);

    boolean existsByTerminalIdAndStatus(UUID terminalId, ERegisterSessionStatus status);

    Page<POSRegisterSession> findByHotelBranchId(UUID hotelBranchId, Pageable pageable);

    Page<POSRegisterSession> findByHotelBranchIdAndStatus(UUID hotelBranchId, ERegisterSessionStatus status, Pageable pageable);
}

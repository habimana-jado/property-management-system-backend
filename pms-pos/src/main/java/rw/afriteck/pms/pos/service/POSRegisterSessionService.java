package rw.afriteck.pms.pos.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import rw.afriteck.pms.pos.dtos.CloseRegisterSessionRequest;
import rw.afriteck.pms.pos.enums.ERegisterSessionStatus;
import rw.afriteck.pms.pos.dtos.OpenRegisterSessionRequest;
import rw.afriteck.pms.pos.dtos.POSRegisterSessionResponse;

import java.util.Optional;
import java.util.UUID;

public interface POSRegisterSessionService {

    POSRegisterSessionResponse open(OpenRegisterSessionRequest request);

    POSRegisterSessionResponse close(UUID id, CloseRegisterSessionRequest request);

    POSRegisterSessionResponse findById(UUID id);

    POSRegisterSessionResponse getActiveSession(UUID terminalId);

    /** Same as {@link #getActiveSession} but an empty result (no shift started) is not an error. */
    Optional<POSRegisterSessionResponse> findActiveSession(UUID terminalId);

    /** Sessions of a branch, newest first; {@code status} null means both open and closed. */
    Page<POSRegisterSessionResponse> findByBranch(UUID hotelBranchId, ERegisterSessionStatus status, Pageable pageable);
}

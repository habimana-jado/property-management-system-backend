package rw.afriteck.pms.web.pos;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.common.exception.ResourceNotFoundException;
import rw.afriteck.pms.common.security.BranchAccessGuard;
import rw.afriteck.pms.property.dtos.HotelBranchResponse;
import rw.afriteck.pms.property.service.HotelBranchService;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Which branch a POS list or setup screen is about. A branch-bound account is locked to its token's branch (the token
 * decides, never the request); a hotel-wide account picks a branch, chosen automatically when the hotel has only one.
 * The POS services check the branch themselves, but every branch id that comes from a request is still matched
 * against this scope first.
 */
@Component
@RequiredArgsConstructor
public class PosScope {

    private final BranchAccessGuard guard;
    private final HotelBranchService branches;

    public record Scope(List<HotelBranchResponse> branches, boolean branchLocked, HotelBranchResponse branch) {
        public UUID branchId() { return branch == null ? null : branch.id(); }
    }

    public Scope resolve(StaffPrincipal me, UUID branchId) {
        List<HotelBranchResponse> all = branches.findByHotelAndActive(me.hotelId(), PageRequest.of(0, 100)).getContent()
                .stream().sorted(Comparator.comparing(HotelBranchResponse::name, String.CASE_INSENSITIVE_ORDER)).toList();
        Optional<UUID> locked = guard.restrictedBranchId();

        HotelBranchResponse branch;
        if (locked.isPresent()) {
            branch = byId(all, locked.get());
        } else if (branchId != null) {
            branch = byId(all, branchId);
        } else {
            branch = all.size() == 1 ? all.getFirst() : null;
        }
        return new Scope(all, locked.isPresent(), branch);
    }

    /** For writes: the branch the request names must be the one the user is working in. */
    static UUID requireBranch(Scope s, UUID branchId) {
        if (s.branch() == null || branchId == null || !s.branch().id().equals(branchId)) {
            throw new ResourceNotFoundException("Hotel Branch", branchId);
        }
        return branchId;
    }

    private static HotelBranchResponse byId(List<HotelBranchResponse> all, UUID id) {
        return all.stream().filter(b -> b.id().equals(id)).findFirst().orElse(null);
    }
}

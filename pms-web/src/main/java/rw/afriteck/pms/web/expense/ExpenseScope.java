package rw.afriteck.pms.web.expense;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.common.security.BranchAccessGuard;
import rw.afriteck.pms.property.dtos.HotelBranchResponse;
import rw.afriteck.pms.property.service.HotelBranchService;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Branches for the expense screens. A bill with no branch belongs to the whole hotel, so a hotel-wide account may
 * leave the branch empty; a branch-bound account is locked to the branch in its token (the service enforces it too).
 */
@Component
@RequiredArgsConstructor
class ExpenseScope {

    private final BranchAccessGuard guard;
    private final HotelBranchService branches;

    public record Scope(List<HotelBranchResponse> branches, UUID lockedBranchId, String lockedBranchName) {
        public boolean locked() { return lockedBranchId != null; }

        public boolean hasChoice() { return lockedBranchId == null && branches.size() > 1; }

        public String nameOf(UUID branchId) {
            if (branchId == null) return null;
            return branches.stream().filter(b -> b.id().equals(branchId)).map(HotelBranchResponse::name).findFirst().orElse(null);
        }
    }

    Scope resolve(StaffPrincipal me) {
        List<HotelBranchResponse> all = branches.findByHotelAndActive(me.hotelId(), PageRequest.of(0, 100)).getContent()
                .stream().sorted(Comparator.comparing(HotelBranchResponse::name, String.CASE_INSENSITIVE_ORDER)).toList();
        UUID locked = guard.restrictedBranchId().orElse(null);
        String name = locked == null ? null : all.stream().filter(b -> b.id().equals(locked))
                .map(HotelBranchResponse::name).findFirst().orElse(null);
        return new Scope(all, locked, name);
    }
}

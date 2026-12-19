package rw.afriteck.pms.web.pos;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import rw.afriteck.pms.auth.dtos.StaffResponse;
import rw.afriteck.pms.auth.service.StaffService;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Staff id to display name for one branch, so lists can show the cashier instead of an id. */
@Component
@RequiredArgsConstructor
class StaffNames {

    private final StaffService staff;

    Map<UUID, String> forBranch(UUID branchId) {
        Map<UUID, String> names = new HashMap<>();
        if (branchId == null) return names;
        try {
            for (StaffResponse s : staff.listStaff(branchId)) {
                names.putIfAbsent(s.id(), ((s.firstName() == null ? "" : s.firstName()) + " "
                        + (s.lastName() == null ? "" : s.lastName())).trim());
            }
        } catch (RuntimeException e) {
            // names are decoration: a list still renders without them
        }
        return names;
    }
}

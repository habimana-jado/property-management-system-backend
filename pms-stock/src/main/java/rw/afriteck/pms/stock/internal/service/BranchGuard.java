package rw.afriteck.pms.stock.internal.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import rw.afriteck.pms.common.exception.ForbiddenException;
import rw.afriteck.pms.common.security.CurrentUserService;
import rw.afriteck.pms.common.tenant.HotelDirectory;
import rw.afriteck.pms.common.tenant.TenantContext;
import rw.afriteck.pms.stock.api.StockBranchSelection;
import rw.afriteck.pms.stock.internal.model.Store;

import java.util.UUID;

/**
 * Branch scoping for the web-facing stock services.
 *
 * A branch-bound account always works on the branch in its token; request input can never change that.
 * A hotel-wide account (no branch in the token) may work on one branch that the calling layer selected through
 * {@link StockBranchSelection}, and only if that branch belongs to the current hotel. Without a selection it is
 * refused with BRANCH_REQUIRED, as before.
 * Entities that belong to another branch are treated exactly like entities that do not exist
 * (each service throws its usual "unknown/not found" error), so ids cannot be probed across branches.
 *
 * Not used by StockApi (consumeForSale / reverseConsumption): the outlet modules scope their own sales.
 * Catalog data (units, categories, items, recipes) is shared by all branches of the deployment on purpose.
 */
@Component
@RequiredArgsConstructor
class BranchGuard {

    private final CurrentUserService currentUser;
    /** Optional so module tests without a hotel registry still start; without it a selection is never honoured. */
    private final ObjectProvider<HotelDirectory> hotels;

    /** The branch to work on: the token's, else a valid selection by a hotel-wide account. Throws otherwise. */
    UUID currentBranchId() {
        UUID tokenBranch = currentUser.requireCurrentHotelBranchId();
        if (tokenBranch != null) {
            return tokenBranch;
        }
        UUID chosen = StockBranchSelection.current().orElse(null);
        if (chosen != null) {
            HotelDirectory directory = hotels.getIfAvailable();
            if (directory != null && directory.branchBelongsToHotel(chosen, TenantContext.require())) {
                return chosen;
            }
        }
        throw new ForbiddenException("BRANCH_REQUIRED",
                "This operation needs an account assigned to a branch, or a branch selected by a hotel-wide account");
    }

    /** True when the store belongs to the branch the caller is working on. */
    boolean inCurrentBranch(Store store) {
        return currentBranchId().equals(store.getBranch().getId());
    }
}

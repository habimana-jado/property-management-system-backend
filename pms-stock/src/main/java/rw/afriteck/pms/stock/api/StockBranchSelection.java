package rw.afriteck.pms.stock.api;

import java.util.Optional;
import java.util.UUID;

/**
 * The branch a hotel-wide account (no branch in its token) has chosen to work on, for the current thread only.
 * <p>
 * Set by a caller that owns the request (the web UI's interceptor) and cleared when the request ends, like
 * TenantContext. The stock services honour it ONLY for accounts without a token branch, and only after checking
 * that the branch belongs to the current hotel; a branch-bound account always uses its token's branch.
 * The REST API never sets it, so API behaviour is unchanged (a hotel-wide account still gets BRANCH_REQUIRED).
 */
public final class StockBranchSelection {

    private static final ThreadLocal<UUID> CHOSEN = new ThreadLocal<>();

    private StockBranchSelection() {}

    public static void select(UUID branchId) {
        if (branchId == null) CHOSEN.remove(); else CHOSEN.set(branchId);
    }

    public static Optional<UUID> current() {
        return Optional.ofNullable(CHOSEN.get());
    }

    public static void clear() {
        CHOSEN.remove();
    }
}

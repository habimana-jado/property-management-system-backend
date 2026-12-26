package rw.afriteck.pms.common.discount;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * The discount of a bill or sale as it stands: the rule (type and value), what it comes to in money at the current
 * subtotal, why, and who gave it. {@code type} is null when there is no discount.
 */
public record DiscountInfo(
        EDiscountType type,
        BigDecimal value,
        BigDecimal amount,
        String reason,
        UUID appliedByUserId,
        Instant appliedAt
) {
    public static DiscountInfo none() {
        return new DiscountInfo(null, null, BigDecimal.ZERO, null, null, null);
    }

    public boolean present() {
        return type != null && amount != null && amount.signum() > 0;
    }
}

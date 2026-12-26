package rw.afriteck.pms.common.discount;

import java.math.BigDecimal;

/** Applies (or replaces) the discount of one bill or sale. The reason is mandatory: discounts are audited. */
public record ApplyDiscountRequest(EDiscountType type, BigDecimal value, String reason) {
}

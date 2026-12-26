package rw.afriteck.pms.common.discount;

import rw.afriteck.pms.common.exception.BusinessRuleViolationException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The one place that works out a whole-bill discount, shared by the restaurant and the POS so both behave alike.
 * The rule is stored (type + value) and the money amount is recomputed from the current subtotal whenever items change,
 * so a percentage follows the bill while a fixed amount stays fixed. A discount may never take the whole bill: a bill
 * with nothing to pay is a comp, which has its own approval trail.
 */
public final class DiscountMath {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private DiscountMath() {
    }

    /** Money value of the rule on this subtotal, rounded to cents (HALF_UP); zero when there is no rule or no subtotal. */
    public static BigDecimal amount(EDiscountType type, BigDecimal value, BigDecimal subtotal) {
        if (type == null || value == null || subtotal == null || subtotal.signum() <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        BigDecimal raw = type == EDiscountType.PERCENT
                ? subtotal.multiply(value).divide(HUNDRED, 2, RoundingMode.HALF_UP)
                : value;
        return raw.setScale(2, RoundingMode.HALF_UP);
    }

    /** True when the rule, on this subtotal, would leave nothing to pay (used to drop a fixed discount after voids). */
    public static boolean consumesWholeSubtotal(EDiscountType type, BigDecimal value, BigDecimal subtotal) {
        return subtotal != null && subtotal.signum() > 0
                && amount(type, value, subtotal).compareTo(subtotal) >= 0;
    }

    /** Checks a request against the subtotal it would be applied to. Throws a BusinessRuleViolationException. */
    public static void validate(ApplyDiscountRequest request, BigDecimal subtotal) {
        if (request == null || request.type() == null || request.value() == null) {
            throw new BusinessRuleViolationException("INVALID_DISCOUNT", "Choose the discount type and enter its value");
        }
        if (request.reason() == null || request.reason().isBlank()) {
            throw new BusinessRuleViolationException("DISCOUNT_REASON_REQUIRED", "A reason is required for a discount");
        }
        if (request.value().signum() <= 0) {
            throw new BusinessRuleViolationException("INVALID_DISCOUNT", "The discount must be more than zero");
        }
        if (request.type() == EDiscountType.PERCENT && request.value().compareTo(HUNDRED) >= 0) {
            throw new BusinessRuleViolationException("INVALID_DISCOUNT",
                    "A percentage discount must be below 100. To give a bill away use Comp");
        }
        if (subtotal == null || subtotal.signum() <= 0) {
            throw new BusinessRuleViolationException("EMPTY_BILL", "There is nothing to discount yet");
        }
        if (consumesWholeSubtotal(request.type(), request.value(), subtotal)) {
            throw new BusinessRuleViolationException("INVALID_DISCOUNT",
                    "The discount must be less than the subtotal. To give a bill away use Comp");
        }
    }
}

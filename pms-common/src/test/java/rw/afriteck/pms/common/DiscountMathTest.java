package rw.afriteck.pms.common;

import org.junit.jupiter.api.Test;
import rw.afriteck.pms.common.discount.ApplyDiscountRequest;
import rw.afriteck.pms.common.discount.DiscountMath;
import rw.afriteck.pms.common.discount.EDiscountType;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DiscountMathTest {

    private static BigDecimal d(String v) { return new BigDecimal(v); }

    private static ApplyDiscountRequest req(EDiscountType t, String value, String reason) {
        return new ApplyDiscountRequest(t, value == null ? null : d(value), reason);
    }

    @Test
    void a_percentage_is_taken_of_the_subtotal_and_rounded_to_cents() {
        assertThat(DiscountMath.amount(EDiscountType.PERCENT, d("10"), d("12500.00"))).isEqualByComparingTo("1250.00");
        assertThat(DiscountMath.amount(EDiscountType.PERCENT, d("7.5"), d("333.00"))).isEqualByComparingTo("24.98");   // 24.975 rounds up
    }

    @Test
    void a_fixed_amount_stays_fixed_when_the_subtotal_changes() {
        assertThat(DiscountMath.amount(EDiscountType.AMOUNT, d("500"), d("12500.00"))).isEqualByComparingTo("500.00");
        assertThat(DiscountMath.amount(EDiscountType.AMOUNT, d("500"), d("3000.00"))).isEqualByComparingTo("500.00");
    }

    @Test
    void no_rule_or_no_subtotal_means_no_discount() {
        assertThat(DiscountMath.amount(null, null, d("100"))).isEqualByComparingTo("0");
        assertThat(DiscountMath.amount(EDiscountType.PERCENT, d("10"), BigDecimal.ZERO)).isEqualByComparingTo("0");
    }

    @Test
    void a_fixed_discount_that_reaches_the_subtotal_consumes_it() {
        assertThat(DiscountMath.consumesWholeSubtotal(EDiscountType.AMOUNT, d("500"), d("500.00"))).isTrue();
        assertThat(DiscountMath.consumesWholeSubtotal(EDiscountType.AMOUNT, d("500"), d("501.00"))).isFalse();
    }

    @Test
    void a_valid_request_passes() {
        DiscountMath.validate(req(EDiscountType.PERCENT, "10", "Regular customer"), d("1000.00"));
        DiscountMath.validate(req(EDiscountType.AMOUNT, "999.99", "Rounding"), d("1000.00"));
    }

    @Test
    void a_reason_is_required() {
        assertThatThrownBy(() -> DiscountMath.validate(req(EDiscountType.PERCENT, "10", "  "), d("1000")))
                .isInstanceOf(BusinessRuleViolationException.class).hasMessageContaining("reason");
    }

    @Test
    void the_discount_must_leave_something_to_pay() {
        assertThatThrownBy(() -> DiscountMath.validate(req(EDiscountType.PERCENT, "100", "Gift"), d("1000")))
                .isInstanceOf(BusinessRuleViolationException.class).hasMessageContaining("Comp");
        assertThatThrownBy(() -> DiscountMath.validate(req(EDiscountType.AMOUNT, "1000", "Gift"), d("1000")))
                .isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> DiscountMath.validate(req(EDiscountType.AMOUNT, "1500", "Gift"), d("1000")))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void zero_negative_or_missing_values_and_empty_bills_are_refused() {
        assertThatThrownBy(() -> DiscountMath.validate(req(EDiscountType.PERCENT, "0", "x"), d("1000")))
                .isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> DiscountMath.validate(req(EDiscountType.PERCENT, null, "x"), d("1000")))
                .isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> DiscountMath.validate(req(EDiscountType.PERCENT, "10", "x"), BigDecimal.ZERO))
                .isInstanceOf(BusinessRuleViolationException.class);
    }
}

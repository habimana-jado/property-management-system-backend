package rw.afriteck.pms.web.support;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import rw.afriteck.pms.common.discount.ApplyDiscountRequest;
import rw.afriteck.pms.common.discount.EDiscountType;

import java.math.BigDecimal;

/** The discount dialog of the restaurant table page and of the POS cart: percent or amount, its value and why. */
@Getter
@Setter
public class DiscountForm {

    @NotNull
    private EDiscountType type = EDiscountType.PERCENT;

    @NotNull
    @DecimalMin("0.01")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal value;

    @NotBlank
    @Size(max = 255)
    private String reason;

    public ApplyDiscountRequest toRequest() {
        return new ApplyDiscountRequest(type, value, reason == null ? null : reason.trim());
    }
}

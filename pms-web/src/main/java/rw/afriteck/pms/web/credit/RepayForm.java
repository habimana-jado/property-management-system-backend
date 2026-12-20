package rw.afriteck.pms.web.credit;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import rw.afriteck.pms.common.enums.EPaymentMethod;

import java.math.BigDecimal;

@Getter
@Setter
public class RepayForm {
    @NotNull
    @DecimalMin("0.01")
    @Digits(integer = 12, fraction = 2)
    private BigDecimal amount;

    @NotNull
    private EPaymentMethod method = EPaymentMethod.CASH;

    @Size(max = 100)
    private String reference;
}

package rw.afriteck.pms.web.pos;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/** An amount of cash: the opening float of a shift, or the cash counted when it closes. */
@Getter
@Setter
public class CashForm {
    @NotNull
    @DecimalMin("0.00")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal amount;
}

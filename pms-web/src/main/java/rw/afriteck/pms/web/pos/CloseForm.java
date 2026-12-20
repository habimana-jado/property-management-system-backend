package rw.afriteck.pms.web.pos;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Closing a shift: cash counted in the drawer, and the card and mobile money totals read off the card terminal and
 * the mobile money statement. All three are required (enter 0 when the method was not used), so a closed shift is
 * always reconciled for every method.
 */
@Getter
@Setter
public class CloseForm {

    @NotNull
    @DecimalMin("0.00")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal amount;          // cash; named "amount" like the open form so the dialog scripts are shared

    @NotNull
    @DecimalMin("0.00")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal card;

    @NotNull
    @DecimalMin("0.00")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal mobileMoney;
}

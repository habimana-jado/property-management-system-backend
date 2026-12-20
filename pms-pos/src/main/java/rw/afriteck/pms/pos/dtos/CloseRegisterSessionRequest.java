package rw.afriteck.pms.pos.dtos;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Closing a shift: the cash counted in the drawer, plus the totals the cashier read off the card terminal and the
 * mobile money statement for the shift. A method left {@code null} is simply not reconciled (no variance is stored),
 * which keeps clients that only know about cash working.
 */
public record CloseRegisterSessionRequest(
        @NotNull @DecimalMin(value = "0.0", inclusive = true) BigDecimal actualClosingCash,
        @DecimalMin(value = "0.0", inclusive = true) BigDecimal declaredCard,
        @DecimalMin(value = "0.0", inclusive = true) BigDecimal declaredMobileMoney
) {
    /** Cash only, as before. */
    public CloseRegisterSessionRequest(BigDecimal actualClosingCash) {
        this(actualClosingCash, null, null);
    }
}

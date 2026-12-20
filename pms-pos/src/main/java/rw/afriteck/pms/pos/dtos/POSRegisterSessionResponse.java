package rw.afriteck.pms.pos.dtos;

import rw.afriteck.pms.pos.enums.ERegisterSessionStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record POSRegisterSessionResponse(
        UUID id,
        UUID terminalId,
        UUID hotelBranchId,
        UUID cashierId,
        BigDecimal openingCash,
        BigDecimal expectedClosingCash,
        BigDecimal actualClosingCash,
        BigDecimal variance,
        ERegisterSessionStatus status,
        LocalDateTime openedAt,
        LocalDateTime closedAt,
        BigDecimal expectedCard,
        BigDecimal declaredCard,
        BigDecimal cardVariance,
        BigDecimal expectedMobileMoney,
        BigDecimal declaredMobileMoney,
        BigDecimal mobileMoneyVariance,
        BigDecimal creditSalesTotal
) {
    /** True when the closed shift is off in cash, card or mobile money. Open shifts and undeclared methods count as no difference. */
    public boolean hasDifference() {
        return nonZero(variance) || nonZero(cardVariance) || nonZero(mobileMoneyVariance);
    }

    private static boolean nonZero(BigDecimal v) {
        return v != null && v.signum() != 0;
    }
}

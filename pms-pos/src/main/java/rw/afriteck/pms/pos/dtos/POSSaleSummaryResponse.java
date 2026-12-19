package rw.afriteck.pms.pos.dtos;

import rw.afriteck.pms.pos.enums.ESaleStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** One row of a sales list: no items, so a page of sales stays cheap. */
public record POSSaleSummaryResponse(
        UUID id,
        String saleNumber,
        UUID cashierId,
        UUID customerId,
        ESaleStatus status,
        BigDecimal grandTotal,
        LocalDateTime startedAt,
        LocalDateTime completedAt,
        UUID registerSessionId
) {
}

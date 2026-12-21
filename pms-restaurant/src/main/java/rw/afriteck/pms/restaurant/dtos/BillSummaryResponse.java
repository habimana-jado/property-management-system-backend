package rw.afriteck.pms.restaurant.dtos;

import rw.afriteck.pms.restaurant.enums.EBillStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** One row of the bill history. amountPaid counts completed payments only. */
public record BillSummaryResponse(
        UUID id,
        String billNo,
        EBillStatus billStatus,
        String restaurantName,
        String tableNumber,
        BigDecimal totalAmount,
        BigDecimal amountPaid,
        Instant openedAt
) {}

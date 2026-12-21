package rw.afriteck.pms.restaurant.dtos;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A bill line as it happened, voided lines included. */
public record BillItemRecord(
        UUID id,
        String menuItemName,
        Integer quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal,
        String remarks,
        boolean voided,
        String voidReason,
        Instant voidedAt
) {}

package rw.afriteck.pms.restaurant.dtos;

import rw.afriteck.pms.restaurant.enums.EBillStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Filters for the bill history; every field is optional. {@code from} is inclusive and {@code to} exclusive (both
 * compared with the time the bill was opened). A branch-bound caller is always limited to its own branch,
 * whatever {@code branchId} says.
 */
public record BillSearchCriteria(
        UUID branchId,
        UUID restaurantId,
        EBillStatus status,
        Instant from,
        Instant to,
        String billNo
) {}

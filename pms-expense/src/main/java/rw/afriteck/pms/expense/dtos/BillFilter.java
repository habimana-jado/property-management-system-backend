package rw.afriteck.pms.expense.dtos;

import rw.afriteck.pms.expense.enums.EVendorBillStatus;

import java.time.LocalDate;
import java.util.UUID;

public record BillFilter(EVendorBillStatus status, UUID vendorId, UUID branchId,
                         LocalDate from, LocalDate to, boolean overdueOnly) {}

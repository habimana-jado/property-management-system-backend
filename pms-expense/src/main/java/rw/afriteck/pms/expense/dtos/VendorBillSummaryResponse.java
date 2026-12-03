package rw.afriteck.pms.expense.dtos;

import rw.afriteck.pms.expense.enums.EVendorBillStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record VendorBillSummaryResponse(UUID id, UUID vendorId, String vendorName, UUID branchId,
                                        String vendorInvoiceNo, LocalDate billDate, LocalDate dueDate,
                                        EVendorBillStatus status, boolean overdue, BigDecimal totalAmount,
                                        BigDecimal amountPaid, BigDecimal balance) {}

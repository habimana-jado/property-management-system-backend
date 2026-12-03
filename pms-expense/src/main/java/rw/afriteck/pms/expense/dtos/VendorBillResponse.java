package rw.afriteck.pms.expense.dtos;

import rw.afriteck.pms.expense.enums.EVendorBillStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record VendorBillResponse(UUID id, UUID vendorId, String vendorName, UUID branchId, String vendorInvoiceNo,
                                 LocalDate billDate, LocalDate dueDate, EVendorBillStatus status, boolean overdue,
                                 BigDecimal subtotal, BigDecimal taxAmount, BigDecimal totalAmount,
                                 BigDecimal amountPaid, BigDecimal balance, String notes, UUID stockDocumentId,
                                 String cancelReason, List<VendorBillLineResponse> lines,
                                 List<VendorPaymentResponse> payments) {}

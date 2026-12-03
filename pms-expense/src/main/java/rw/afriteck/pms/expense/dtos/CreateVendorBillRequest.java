package rw.afriteck.pms.expense.dtos;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * payNow is for the common case, a vendor paid in full on delivery: the bill and its payment are saved together.
 * Leave it out when the bill is to be paid later.
 */
public record CreateVendorBillRequest(
        @NotNull UUID vendorId,
        UUID branchId,
        @Size(max = 60) String vendorInvoiceNo,
        @NotNull LocalDate billDate,
        LocalDate dueDate,
        @DecimalMin("0.00") BigDecimal taxAmount,
        @Size(max = 500) String notes,
        UUID stockDocumentId,
        @NotEmpty @Valid List<VendorBillLineRequest> lines,
        @Valid RecordVendorPaymentRequest payNow) {}

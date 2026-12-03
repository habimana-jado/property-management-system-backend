package rw.afriteck.pms.expense.dtos;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import rw.afriteck.pms.common.enums.EPaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecordVendorPaymentRequest(
        @NotNull @DecimalMin("0.01") BigDecimal amount,
        @NotNull EPaymentMethod method,
        @Size(max = 100) String reference,
        LocalDate paidOn) {}

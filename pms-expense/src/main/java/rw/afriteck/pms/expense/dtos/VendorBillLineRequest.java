package rw.afriteck.pms.expense.dtos;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

/** One thing on the invoice: the chickens, the transport, the electricity. */
public record VendorBillLineRequest(
        @NotBlank @Size(max = 255) String description,
        @NotNull UUID categoryId,
        @NotNull @DecimalMin("0.001") BigDecimal quantity,
        @NotNull @DecimalMin("0.00") BigDecimal unitPrice) {}

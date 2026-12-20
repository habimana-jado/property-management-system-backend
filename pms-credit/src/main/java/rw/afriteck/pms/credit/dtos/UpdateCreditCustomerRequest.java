package rw.afriteck.pms.credit.dtos;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** The phone number is the customer's identity and cannot be changed. */
public record UpdateCreditCustomerRequest(
        @NotBlank String fullName,
        @NotNull @DecimalMin("0.00") BigDecimal creditLimit,
        boolean creditAllowed
) {}

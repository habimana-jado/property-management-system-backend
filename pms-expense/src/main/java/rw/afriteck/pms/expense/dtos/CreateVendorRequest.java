package rw.afriteck.pms.expense.dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateVendorRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 30) String phone,
        @Email @Size(max = 150) String email,
        @Size(max = 50) String tinNumber,
        @Size(max = 255) String address,
        @Size(max = 500) String notes) {}

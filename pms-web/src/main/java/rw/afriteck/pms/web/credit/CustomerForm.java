package rw.afriteck.pms.web.credit;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/** Create and edit. The phone number is only used when creating: it is the customer's identity. */
@Getter
@Setter
public class CustomerForm {
    @NotBlank
    @Size(max = 150)
    private String fullName;

    @Size(max = 30)
    private String phoneNumber;

    @NotNull
    @DecimalMin("0.00")
    @Digits(integer = 12, fraction = 2)
    private BigDecimal creditLimit = BigDecimal.ZERO;

    private boolean creditAllowed = true;

    public void setFullName(String v) { this.fullName = v == null ? null : v.trim(); }
    public void setPhoneNumber(String v) { this.phoneNumber = v == null ? null : v.trim(); }
}

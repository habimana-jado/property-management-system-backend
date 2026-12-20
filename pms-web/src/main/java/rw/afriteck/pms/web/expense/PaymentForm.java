package rw.afriteck.pms.web.expense;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;
import rw.afriteck.pms.common.enums.EPaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A payment to a vendor against one bill. */
@Getter
@Setter
public class PaymentForm {

    @NotNull
    @DecimalMin("0.01")
    @Digits(integer = 10, fraction = 2)
    private BigDecimal amount;

    @NotNull
    private EPaymentMethod method = EPaymentMethod.CASH;

    @Size(max = 100)
    private String reference;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate paidOn;
}

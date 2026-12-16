package rw.afriteck.pms.web.restaurant;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import rw.afriteck.pms.common.enums.EPaymentMethod;

import java.math.BigDecimal;

@Getter
@Setter
public class PaymentForm {
    @NotNull
    @DecimalMin("0.01")
    private BigDecimal amount;
    @NotNull
    private EPaymentMethod method;
    @Size(max = 100)
    private String reference;
}

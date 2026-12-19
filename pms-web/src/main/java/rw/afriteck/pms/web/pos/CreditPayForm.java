package rw.afriteck.pms.web.pos;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;
import rw.afriteck.pms.common.enums.EPaymentMethod;
import rw.afriteck.pms.pos.dtos.TenderRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Closing a sale on credit: the customer, the due date and an optional up-front payment. */
@Getter
@Setter
public class CreditPayForm {

    @NotNull
    private UUID customerId;

    @NotNull
    @FutureOrPresent
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dueDate;

    private EPaymentMethod method = EPaymentMethod.CASH;

    @DecimalMin("0.00")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal amount;

    @Size(max = 100)
    private String reference;

    public List<TenderRequest> tenderRequests() {
        if (amount == null || amount.signum() <= 0) return List.of();
        String ref = reference == null || reference.isBlank() ? null : reference.trim();
        return List.of(new TenderRequest(method == null ? EPaymentMethod.CASH : method, amount, ref));
    }
}

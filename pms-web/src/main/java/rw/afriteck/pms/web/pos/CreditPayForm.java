package rw.afriteck.pms.web.pos;

import jakarta.validation.Valid;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;
import rw.afriteck.pms.pos.dtos.TenderRequest;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Closing a sale on credit: the customer, the due date and what is paid now (none, part, in one or two methods).
 * Whatever is not paid now becomes the customer's debt; the service checks the credit limit and that something
 * is really left on credit.
 */
@Getter
@Setter
public class CreditPayForm {

    @NotNull
    private UUID customerId;

    @NotNull
    @FutureOrPresent
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dueDate;

    @Valid
    @Size(max = 5)
    private List<PayForm.Line> tenders = new ArrayList<>();

    /** The lines that carry an amount, as service requests. */
    public List<TenderRequest> tenderRequests() {
        PayForm paid = new PayForm();
        paid.setTenders(tenders);
        return paid.tenderRequests();
    }
}

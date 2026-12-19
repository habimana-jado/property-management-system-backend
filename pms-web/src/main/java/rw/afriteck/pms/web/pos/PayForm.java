package rw.afriteck.pms.web.pos;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import rw.afriteck.pms.common.enums.EPaymentMethod;
import rw.afriteck.pms.pos.dtos.TenderRequest;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Payment of a sale: one to three tender lines (cash plus mobile money, say). Lines without an amount are ignored,
 * so the unused rows of the dialog cost nothing. The sale total is never read from the form; the service compares
 * the tenders with the sale's own total.
 */
@Getter
@Setter
public class PayForm {

    @Valid
    @Size(max = 5)
    private List<Line> tenders = new ArrayList<>();

    @Getter
    @Setter
    public static class Line {
        private EPaymentMethod method = EPaymentMethod.CASH;

        @DecimalMin("0.00")
        @Digits(integer = 8, fraction = 2)
        private BigDecimal amount;

        @Size(max = 100)
        private String reference;
    }

    /** The lines that carry an amount, as service requests. */
    public List<TenderRequest> tenderRequests() {
        List<TenderRequest> out = new ArrayList<>();
        for (Line l : tenders) {
            if (l == null || l.getAmount() == null || l.getAmount().signum() <= 0) continue;
            String ref = l.getReference() == null || l.getReference().isBlank() ? null : l.getReference().trim();
            out.add(new TenderRequest(l.getMethod() == null ? EPaymentMethod.CASH : l.getMethod(), l.getAmount(), ref));
        }
        return out;
    }

    public BigDecimal total() {
        return tenderRequests().stream().map(TenderRequest::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}

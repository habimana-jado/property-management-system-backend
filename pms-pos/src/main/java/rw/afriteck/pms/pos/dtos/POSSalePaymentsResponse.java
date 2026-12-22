package rw.afriteck.pms.pos.dtos;

import rw.afriteck.pms.payment.dtos.PaymentRecord;

import java.math.BigDecimal;
import java.util.List;

/**
 * How one sale was settled: every completed payment (method, amount, reference), the total paid, and what was put on
 * credit (the part of an ON_CREDIT sale not paid at the till; zero for any other sale). Voided payments are left out.
 */
public record POSSalePaymentsResponse(
        List<PaymentRecord> lines,
        BigDecimal paid,
        BigDecimal onCredit
) {
}

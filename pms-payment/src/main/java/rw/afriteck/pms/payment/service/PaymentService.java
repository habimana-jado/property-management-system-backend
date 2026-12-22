package rw.afriteck.pms.payment.service;

import rw.afriteck.pms.common.enums.EPayableType;
import rw.afriteck.pms.payment.dtos.PaymentResult;
import rw.afriteck.pms.payment.dtos.ProcessPaymentRequest;

import rw.afriteck.pms.payment.dtos.PaymentRecord;
import rw.afriteck.pms.payment.dtos.PaymentTotal;
import java.time.Instant;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface PaymentService {
    PaymentResult processPayment(ProcessPaymentRequest paymentRequest);

    BigDecimal sumPaidAmount(UUID payableId, EPayableType payableType);

    /**
     * Completed payments of one payable type paid in [from, to), summed per payable, payment method and recording user
     * (for daily takings; the caller decides which payables belong to its restaurant, branch or till).
     */
    List<PaymentTotal> totalsBetween(EPayableType payableType, Instant from, Instant to);

    /** Every payment recorded against the payable, oldest first, including voided ones (for history screens). */
    List<PaymentRecord> listPayments(UUID payableId, EPayableType payableType);

    /** The same for many payables of one type in a single query: payments per payable id, oldest first. */
    Map<UUID, List<PaymentRecord>> listPayments(Collection<UUID> payableIds, EPayableType payableType);
}

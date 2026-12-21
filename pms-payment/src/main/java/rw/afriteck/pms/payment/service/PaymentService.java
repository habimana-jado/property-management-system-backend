package rw.afriteck.pms.payment.service;

import rw.afriteck.pms.common.enums.EPayableType;
import rw.afriteck.pms.payment.dtos.PaymentResult;
import rw.afriteck.pms.payment.dtos.ProcessPaymentRequest;

import rw.afriteck.pms.payment.dtos.PaymentRecord;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface PaymentService {
    PaymentResult processPayment(ProcessPaymentRequest paymentRequest);

    BigDecimal sumPaidAmount(UUID payableId, EPayableType payableType);

    /** Every payment recorded against the payable, oldest first, including voided ones (for history screens). */
    List<PaymentRecord> listPayments(UUID payableId, EPayableType payableType);
}

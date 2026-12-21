package rw.afriteck.pms.payment.dtos;

import rw.afriteck.pms.common.enums.EPaymentMethod;
import rw.afriteck.pms.payment.enums.EPaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** One payment received against something payable (a bill, a sale, a receivable), for history screens. */
public record PaymentRecord(
        UUID id,
        BigDecimal amount,
        EPaymentMethod method,
        EPaymentStatus status,
        Instant paidAt,
        String reference
) {}

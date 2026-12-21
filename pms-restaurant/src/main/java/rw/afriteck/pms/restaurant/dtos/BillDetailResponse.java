package rw.afriteck.pms.restaurant.dtos;

import rw.afriteck.pms.payment.dtos.PaymentRecord;
import rw.afriteck.pms.restaurant.enums.EBillStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Everything about one bill for the history screen: lines (voided ones too), payments, how it was closed and how it
 * relates to other bills. remainingBalance is only non-zero while the bill is still open for payment.
 */
public record BillDetailResponse(
        UUID id,
        String billNo,
        EBillStatus billStatus,
        String restaurantName,
        UUID tableId,
        String tableNumber,
        Instant openedAt,
        BigDecimal subtotal,
        BigDecimal taxAmount,
        BigDecimal discountAmount,
        BigDecimal totalAmount,
        BigDecimal amountPaid,
        BigDecimal remainingBalance,
        String compReason,
        String compAuthorizedBy,
        Instant compedAt,
        String mergedIntoBillNo,
        String splitFromBillNo,
        List<BillItemRecord> items,
        List<PaymentRecord> payments
) {}

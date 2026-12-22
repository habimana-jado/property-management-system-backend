package rw.afriteck.pms.payment.dtos;

import rw.afriteck.pms.common.enums.EPaymentMethod;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Completed payments against one payable, by payment method and by the user who recorded them. recordedByUserId is
 * null for payments saved before auditing recorded who took them.
 */
public record PaymentTotal(UUID payableId, EPaymentMethod method, UUID recordedByUserId, BigDecimal amount) {}

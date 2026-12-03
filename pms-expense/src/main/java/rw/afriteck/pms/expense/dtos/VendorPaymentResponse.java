package rw.afriteck.pms.expense.dtos;

import rw.afriteck.pms.common.enums.EPaymentMethod;
import rw.afriteck.pms.expense.enums.EVendorPaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record VendorPaymentResponse(UUID id, BigDecimal amount, EPaymentMethod method, LocalDate paidOn,
                                    String reference, EVendorPaymentStatus status, String voidReason) {}

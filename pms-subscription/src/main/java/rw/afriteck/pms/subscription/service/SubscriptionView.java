package rw.afriteck.pms.subscription.service;

import rw.afriteck.pms.common.subscription.AccessLevel;
import rw.afriteck.pms.subscription.model.SubscriptionStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** A subscription as shown on screens and in the API. */
public record SubscriptionView(UUID hotelId, String planCode, String planName, BigDecimal monthlyPrice, String currency,
                               SubscriptionStatus status, AccessLevel accessLevel, boolean complimentary, boolean everPaid,
                               LocalDate periodEnd, long daysLeft, LocalDate graceEnd, LocalDate readOnlyEnd) {}

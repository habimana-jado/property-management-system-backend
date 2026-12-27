package rw.afriteck.pms.subscription.service;

import rw.afriteck.pms.common.subscription.AccessLevel;
import rw.afriteck.pms.subscription.model.Subscription;
import rw.afriteck.pms.subscription.model.SubscriptionStatus;

import java.time.LocalDate;

/**
 * The whole lifecycle in one place, as pure functions of the dates, so what people may do never depends on whether
 * the daily job has run yet:
 * trial or paid period, then {@code graceDays} of warnings (everything works), then {@code readOnlyDays} of look-only,
 * then payment page only. A complimentary subscription is always active; a cancelled one is always closed.
 */
public final class SubscriptionRules {

    private SubscriptionRules() {}

    public static SubscriptionStatus statusOn(Subscription s, LocalDate today, int graceDays, int readOnlyDays) {
        if (s.getStatus() == SubscriptionStatus.CANCELLED) return SubscriptionStatus.CANCELLED;
        if (s.isComplimentary()) return SubscriptionStatus.ACTIVE;
        LocalDate end = s.getPeriodEnd();
        if (!today.isAfter(end)) return s.isEverPaid() ? SubscriptionStatus.ACTIVE : SubscriptionStatus.TRIAL;
        LocalDate graceEnd = end.plusDays(graceDays);
        if (!today.isAfter(graceEnd)) return SubscriptionStatus.PAST_DUE;
        if (!today.isAfter(graceEnd.plusDays(readOnlyDays))) return SubscriptionStatus.READ_ONLY;
        return SubscriptionStatus.SUSPENDED;
    }

    public static AccessLevel levelOf(SubscriptionStatus status) {
        return switch (status) {
            case TRIAL, ACTIVE, PAST_DUE -> AccessLevel.FULL;
            case READ_ONLY -> AccessLevel.READ_ONLY;
            case SUSPENDED -> AccessLevel.PAYMENT_ONLY;
            case CANCELLED -> AccessLevel.BLOCKED;
        };
    }

    /** A running period gets the months added to its end; an expired one starts again today. */
    public static LocalDate extendedEnd(LocalDate currentEnd, LocalDate today, int months) {
        LocalDate base = currentEnd.isBefore(today) ? today : currentEnd;
        return base.plusMonths(months);
    }
}

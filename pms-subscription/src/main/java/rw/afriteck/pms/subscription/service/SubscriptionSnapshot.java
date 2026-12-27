package rw.afriteck.pms.subscription.service;

import rw.afriteck.pms.common.subscription.AccessLevel;
import rw.afriteck.pms.subscription.model.SubscriptionStatus;

import java.time.LocalDate;

/** The subscription state of one hotel on one day: what the banner and the access checks need. */
public record SubscriptionSnapshot(SubscriptionStatus status, AccessLevel level, boolean complimentary,
                                   LocalDate periodEnd, long daysLeft) {

    /** No subscription at all (should not happen after the backfill): treated as unrestricted. */
    public static SubscriptionSnapshot unrestricted() {
        return new SubscriptionSnapshot(SubscriptionStatus.ACTIVE, AccessLevel.FULL, true, LocalDate.MAX, Long.MAX_VALUE);
    }
}

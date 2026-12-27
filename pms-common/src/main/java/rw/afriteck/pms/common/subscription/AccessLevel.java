package rw.afriteck.pms.common.subscription;

/** What a hotel's subscription currently lets its people do. */
public enum AccessLevel {
    /** Everything (trial, paid, or a short grace period after the end). */
    FULL,
    /** Sign in and look, but change nothing (except paying and changing one's own password). */
    READ_ONLY,
    /** Sign in to the subscription page to pay, and nothing else. */
    PAYMENT_ONLY,
    /** Cancelled: signing in is refused. */
    BLOCKED;

    public boolean allowsChanges() { return this == FULL; }
}

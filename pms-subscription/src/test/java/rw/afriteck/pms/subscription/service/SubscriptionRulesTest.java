package rw.afriteck.pms.subscription.service;

import org.junit.jupiter.api.Test;
import rw.afriteck.pms.common.subscription.AccessLevel;
import rw.afriteck.pms.subscription.model.Subscription;
import rw.afriteck.pms.subscription.model.SubscriptionStatus;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class SubscriptionRulesTest {

    private static final int GRACE = 3;
    private static final int READ_ONLY = 14;
    private final LocalDate end = LocalDate.parse("2027-03-10");

    private Subscription sub(boolean everPaid) {
        Subscription s = new Subscription();
        s.setPeriodEnd(end);
        s.setEverPaid(everPaid);
        s.setStatus(SubscriptionStatus.TRIAL);
        return s;
    }

    private SubscriptionStatus on(Subscription s, String day) {
        return SubscriptionRules.statusOn(s, LocalDate.parse(day), GRACE, READ_ONLY);
    }

    @Test
    void aRunningTrialOrPaidPeriodIsFullAccessUpToAndIncludingItsLastDay() {
        assertThat(on(sub(false), "2027-03-01")).isEqualTo(SubscriptionStatus.TRIAL);
        assertThat(on(sub(false), "2027-03-10")).isEqualTo(SubscriptionStatus.TRIAL);
        assertThat(on(sub(true), "2027-03-10")).isEqualTo(SubscriptionStatus.ACTIVE);
    }

    @Test
    void afterTheEndComesGraceThenReadOnlyThenSuspended() {
        Subscription s = sub(true);

        assertThat(on(s, "2027-03-11")).isEqualTo(SubscriptionStatus.PAST_DUE);
        assertThat(on(s, "2027-03-13")).isEqualTo(SubscriptionStatus.PAST_DUE);         // last grace day
        assertThat(on(s, "2027-03-14")).isEqualTo(SubscriptionStatus.READ_ONLY);
        assertThat(on(s, "2027-03-27")).isEqualTo(SubscriptionStatus.READ_ONLY);        // last read-only day
        assertThat(on(s, "2027-03-28")).isEqualTo(SubscriptionStatus.SUSPENDED);
    }

    @Test
    void whatPeopleMayDoFollowsTheStatus() {
        assertThat(SubscriptionRules.levelOf(SubscriptionStatus.TRIAL)).isEqualTo(AccessLevel.FULL);
        assertThat(SubscriptionRules.levelOf(SubscriptionStatus.ACTIVE)).isEqualTo(AccessLevel.FULL);
        assertThat(SubscriptionRules.levelOf(SubscriptionStatus.PAST_DUE)).isEqualTo(AccessLevel.FULL);
        assertThat(SubscriptionRules.levelOf(SubscriptionStatus.READ_ONLY)).isEqualTo(AccessLevel.READ_ONLY);
        assertThat(SubscriptionRules.levelOf(SubscriptionStatus.SUSPENDED)).isEqualTo(AccessLevel.PAYMENT_ONLY);
        assertThat(SubscriptionRules.levelOf(SubscriptionStatus.CANCELLED)).isEqualTo(AccessLevel.BLOCKED);
    }

    @Test
    void aComplimentarySubscriptionIsNeverRestrictedAndACancelledOneAlwaysIs() {
        Subscription free = sub(false);
        free.setComplimentary(true);
        Subscription cancelled = sub(true);
        cancelled.setStatus(SubscriptionStatus.CANCELLED);

        assertThat(on(free, "2030-01-01")).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(on(cancelled, "2027-03-01")).isEqualTo(SubscriptionStatus.CANCELLED);
    }

    @Test
    void extendingARunningPeriodAddsMonthsToItsEndAndAnExpiredOneStartsToday() {
        assertThat(SubscriptionRules.extendedEnd(end, LocalDate.parse("2027-03-01"), 1)).isEqualTo(LocalDate.parse("2027-04-10"));
        assertThat(SubscriptionRules.extendedEnd(end, LocalDate.parse("2027-05-20"), 2)).isEqualTo(LocalDate.parse("2027-07-20"));
    }
}

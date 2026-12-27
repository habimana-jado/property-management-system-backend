package rw.afriteck.pms.web.subscription;

import org.junit.jupiter.api.Test;
import rw.afriteck.pms.common.subscription.AccessLevel;
import rw.afriteck.pms.subscription.model.SubscriptionStatus;
import rw.afriteck.pms.subscription.service.SubscriptionSnapshot;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class SubscriptionBannerAdviceTest {

    private static SubscriptionSnapshot snap(SubscriptionStatus status, long daysLeft, boolean complimentary) {
        return new SubscriptionSnapshot(status, AccessLevel.FULL, complimentary, LocalDate.parse("2027-03-10"), daysLeft);
    }

    @Test
    void aTrialShowsABannerOnlyInItsLastWeek() {
        assertThat(SubscriptionBannerAdvice.bannerFor(snap(SubscriptionStatus.TRIAL, 10, false), true)).isNull();
        assertThat(SubscriptionBannerAdvice.bannerFor(snap(SubscriptionStatus.TRIAL, 7, false), true).key()).isEqualTo("trial");
    }

    @Test
    void aPaidSubscriptionAsksForRenewalInItsLastFiveDays() {
        assertThat(SubscriptionBannerAdvice.bannerFor(snap(SubscriptionStatus.ACTIVE, 6, false), true)).isNull();
        assertThat(SubscriptionBannerAdvice.bannerFor(snap(SubscriptionStatus.ACTIVE, 5, false), true).level()).isEqualTo("warning");
    }

    @Test
    void restrictedAccountsAlwaysShowAWarning() {
        assertThat(SubscriptionBannerAdvice.bannerFor(snap(SubscriptionStatus.PAST_DUE, -1, false), true).key()).isEqualTo("pastdue");
        assertThat(SubscriptionBannerAdvice.bannerFor(snap(SubscriptionStatus.READ_ONLY, -5, false), true).level()).isEqualTo("danger");
        assertThat(SubscriptionBannerAdvice.bannerFor(snap(SubscriptionStatus.SUSPENDED, -30, false), false).canOpen()).isFalse();
    }

    @Test
    void complimentaryHotelsNeverSeeABanner() {
        assertThat(SubscriptionBannerAdvice.bannerFor(snap(SubscriptionStatus.ACTIVE, 1, true), true)).isNull();
    }
}

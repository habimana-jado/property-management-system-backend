package rw.afriteck.pms.web.subscription;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.subscription.security.SubscriptionPermissions;
import rw.afriteck.pms.subscription.service.SubscriptionService;
import rw.afriteck.pms.subscription.service.SubscriptionSnapshot;
import rw.afriteck.pms.web.support.UiUser;

@ControllerAdvice(basePackages = "rw.afriteck.pms.web")
@RequiredArgsConstructor
class SubscriptionBannerAdvice {

    private final SubscriptionService subscriptions;
    private final UiUser uiUser;

    @ModelAttribute("subBanner")
    SubscriptionBanner banner() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof StaffPrincipal me) || me.hotelId() == null) {
            return null;
        }
        return bannerFor(subscriptions.snapshot(me.hotelId()), uiUser.has(SubscriptionPermissions.Code.VIEW));
    }

    /** What to tell people, if anything: a trial or paid period about to end, an overdue payment, a restricted account. */
    static SubscriptionBanner bannerFor(SubscriptionSnapshot s, boolean canOpen) {
        if (s.complimentary()) return null;
        String end = s.periodEnd().toString();
        return switch (s.status()) {
            case TRIAL -> s.daysLeft() <= 7 ? new SubscriptionBanner("info", "trial", s.daysLeft(), end, canOpen) : null;
            case ACTIVE -> s.daysLeft() <= 5 ? new SubscriptionBanner("warning", "renew", s.daysLeft(), end, canOpen) : null;
            case PAST_DUE -> new SubscriptionBanner("warning", "pastdue", 0, end, canOpen);
            case READ_ONLY -> new SubscriptionBanner("danger", "readonly", 0, end, canOpen);
            case SUSPENDED -> new SubscriptionBanner("danger", "suspended", 0, end, canOpen);
            case CANCELLED -> null;
        };
    }
}

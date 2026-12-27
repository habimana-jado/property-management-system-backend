package rw.afriteck.pms.web.subscription;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import rw.afriteck.pms.common.tenant.HotelDirectory;
import rw.afriteck.pms.common.tenant.TenantContext;
import rw.afriteck.pms.subscription.config.SubscriptionProperties;
import rw.afriteck.pms.subscription.security.SubscriptionPermissions;
import rw.afriteck.pms.subscription.service.SubscriptionService;

/** The hotel administrator's view of the subscription: where it stands, when it ends and how to pay. */
@Controller
@RequestMapping("/subscription")
@RequiredArgsConstructor
class SubscriptionController {

    private final SubscriptionService subscriptions;
    private final SubscriptionProperties props;
    private final HotelDirectory hotels;

    @GetMapping
    @PreAuthorize(SubscriptionPermissions.Has.VIEW)
    String page(@RequestParam(required = false) String locked, Model model) {
        model.addAttribute("sub", subscriptions.current());
        model.addAttribute("locked", locked);
        model.addAttribute("payNumber", props.getPayNumber());
        model.addAttribute("payName", props.getPayName());
        model.addAttribute("payNote", props.getPayNote());
        model.addAttribute("payReference", props.getPayReferencePrefix() + "-" + hotels.hotelCodeOf(TenantContext.require()));
        return "subscription/index";
    }
}

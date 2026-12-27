package rw.afriteck.pms.subscription.web;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rw.afriteck.pms.subscription.security.SubscriptionPermissions;
import rw.afriteck.pms.subscription.service.SubscriptionService;
import rw.afriteck.pms.subscription.service.SubscriptionView;

/** The signed-in hotel's own subscription (for the mobile app later; the web page uses the service directly). */
@RestController
@RequestMapping("/api/v1/pms/subscription")
@RequiredArgsConstructor
class HotelSubscriptionController {

    private final SubscriptionService service;

    @GetMapping
    @PreAuthorize(SubscriptionPermissions.Has.VIEW)
    SubscriptionView current() {
        return service.current();
    }
}

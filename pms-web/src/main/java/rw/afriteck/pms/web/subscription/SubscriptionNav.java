package rw.afriteck.pms.web.subscription;

import org.springframework.stereotype.Component;
import rw.afriteck.pms.subscription.security.SubscriptionPermissions;
import rw.afriteck.pms.web.support.NavContributor;
import rw.afriteck.pms.web.support.NavItemDef;
import rw.afriteck.pms.web.support.NavSectionDef;

import java.util.List;

/** The subscription page sits in the Administration module, under the hotel profile and branches. */
@Component
class SubscriptionNav implements NavContributor {

    @Override
    public String module() { return "admin"; }

    @Override
    public int order() { return 15; }

    @Override
    public List<NavSectionDef> sections() {
        return List.of(new NavSectionDef("nav.section.subscription", List.of(
                NavItemDef.of("subscription", "zmdi zmdi-card", "/subscription", SubscriptionPermissions.Code.VIEW))));
    }
}

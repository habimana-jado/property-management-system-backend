package rw.afriteck.pms.web.restaurant;

import org.springframework.stereotype.Component;
import rw.afriteck.pms.restaurant.security.RestaurantPermissions.Code;
import rw.afriteck.pms.web.support.NavContributor;
import rw.afriteck.pms.web.support.NavItemDef;
import rw.afriteck.pms.web.support.NavSectionDef;

import java.util.List;

@Component
class RestaurantNav implements NavContributor {

    @Override
    public String module() { return "restaurant"; }

    @Override
    public List<NavSectionDef> sections() {
        return List.of(new NavSectionDef("nav.section.service", List.of(
                NavItemDef.of("floor", "zmdi zmdi-view-dashboard", "/restaurant/floor", Code.ORDER_PLACE, Code.BILL_VIEW)
                        .withPrefixes("/restaurant/tables"),
                NavItemDef.of("bills", "zmdi zmdi-receipt", "/restaurant/bills", Code.BILL_VIEW)
                        .withPrefixes("/restaurant/bills"),
                NavItemDef.of("takings", "zmdi zmdi-money-box", "/restaurant/takings", Code.TAKINGS_VIEW_ALL))));
    }
}

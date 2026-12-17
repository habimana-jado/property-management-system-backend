package rw.afriteck.pms.web.setup;

import org.springframework.stereotype.Component;
import rw.afriteck.pms.restaurant.security.RestaurantPermissions.Code;
import rw.afriteck.pms.web.support.NavContributor;
import rw.afriteck.pms.web.support.NavItemDef;
import rw.afriteck.pms.web.support.NavSectionDef;

import java.util.List;

@Component
class SetupNav implements NavContributor {
    @Override
    public String module() { return "admin"; }

    @Override
    public int order() { return 20; }                        // after the HOTEL section

    @Override
    public List<NavSectionDef> sections() {
        return List.of(new NavSectionDef("nav.section.setup", List.of(
                NavItemDef.of("restaurants", "zmdi zmdi-cutlery", "/admin/setup/restaurants", Code.SETUP_VIEW, Code.SETUP_MANAGE),
                NavItemDef.of("tables", "zmdi zmdi-view-module", "/admin/setup/tables", Code.SETUP_VIEW, Code.SETUP_MANAGE),
                NavItemDef.of("categories", "zmdi zmdi-label", "/admin/setup/categories", Code.SETUP_VIEW, Code.SETUP_MANAGE),
                NavItemDef.of("menuItems", "zmdi zmdi-receipt", "/admin/setup/menu", Code.SETUP_VIEW, Code.SETUP_MANAGE))));
    }
}

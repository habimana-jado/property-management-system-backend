package rw.afriteck.pms.web.hotel;

import org.springframework.stereotype.Component;
import rw.afriteck.pms.property.security.HotelPermissions;
import rw.afriteck.pms.web.support.NavContributor;
import rw.afriteck.pms.web.support.NavItemDef;
import rw.afriteck.pms.web.support.NavSectionDef;

import java.util.List;

@Component
class HotelNav implements NavContributor {

    @Override
    public String module() { return "admin"; }

    @Override
    public int order() { return 10; }

    @Override
    public List<NavSectionDef> sections() {
        return List.of(new NavSectionDef("nav.section.hotel", List.of(
                NavItemDef.of("hotel", "zmdi zmdi-city-alt", "/hotel",
                        HotelPermissions.Code.PROFILE_VIEW, HotelPermissions.Code.PROFILE_MANAGE))));
    }
}

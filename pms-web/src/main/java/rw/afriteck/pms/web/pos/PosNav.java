package rw.afriteck.pms.web.pos;

import org.springframework.stereotype.Component;
import rw.afriteck.pms.pos.security.PosPermissions.Code;
import rw.afriteck.pms.web.support.NavContributor;
import rw.afriteck.pms.web.support.NavItemDef;
import rw.afriteck.pms.web.support.NavSectionDef;

import java.util.List;

/** The Point of sale module: register, sales and shifts. */
@Component
class PosNav implements NavContributor {

    @Override
    public String module() { return "pos"; }

    @Override
    public List<NavSectionDef> sections() {
        return List.of(new NavSectionDef("nav.section.pos", List.of(
                NavItemDef.of("posRegister", "zmdi zmdi-shopping-cart", "/pos/register", Code.SESSION_VIEW, Code.SALE_CREATE),
                NavItemDef.of("posSales", "zmdi zmdi-receipt", "/pos/sales", Code.SALE_VIEW),
                NavItemDef.of("posSessions", "zmdi zmdi-time", "/pos/sessions", Code.SESSION_VIEW))));
    }
}

package rw.afriteck.pms.web.staff;

import org.springframework.stereotype.Component;
import rw.afriteck.pms.auth.security.AuthPermissions.Code;
import rw.afriteck.pms.web.support.NavContributor;
import rw.afriteck.pms.web.support.NavItemDef;
import rw.afriteck.pms.web.support.NavSectionDef;

import java.util.List;

/** Staff and roles live in the Administration module, after the hotel and restaurant-setup sections. */
@Component
class StaffNav implements NavContributor {
    @Override
    public String module() { return "admin"; }

    @Override
    public int order() { return 30; }

    @Override
    public List<NavSectionDef> sections() {
        return List.of(new NavSectionDef("nav.section.access", List.of(
                NavItemDef.of("staff", "zmdi zmdi-accounts", "/admin/staff", Code.STAFF_VIEW, Code.STAFF_MANAGE),
                NavItemDef.of("roles", "zmdi zmdi-shield-security", "/admin/roles", Code.ROLE_VIEW, Code.ROLE_MANAGE))));
    }
}

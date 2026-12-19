package rw.afriteck.pms.web.pos;

import org.springframework.stereotype.Component;
import rw.afriteck.pms.pos.security.PosPermissions.Code;
import rw.afriteck.pms.web.support.NavContributor;
import rw.afriteck.pms.web.support.NavItemDef;
import rw.afriteck.pms.web.support.NavSectionDef;

import java.util.List;

/** Terminals, categories and products live in the Administration module, like the restaurant setup. */
@Component
class PosSetupNav implements NavContributor {

    @Override
    public String module() { return "admin"; }

    @Override
    public int order() { return 25; }                         // after the restaurant setup section (20)

    @Override
    public List<NavSectionDef> sections() {
        return List.of(new NavSectionDef("nav.section.posSetup", List.of(
                NavItemDef.of("posTerminals", "zmdi zmdi-dock", "/admin/setup/pos/terminals", Code.TERMINAL_VIEW, Code.TERMINAL_MANAGE),
                NavItemDef.of("posCategories", "zmdi zmdi-label", "/admin/setup/pos/categories", Code.CATALOG_VIEW, Code.CATALOG_MANAGE),
                NavItemDef.of("posProducts", "zmdi zmdi-store", "/admin/setup/pos/products", Code.CATALOG_VIEW, Code.CATALOG_MANAGE))));
    }
}

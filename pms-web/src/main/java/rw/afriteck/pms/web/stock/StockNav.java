package rw.afriteck.pms.web.stock;

import org.springframework.stereotype.Component;
import rw.afriteck.pms.stock.web.security.StockPermissions.Code;
import rw.afriteck.pms.web.support.NavContributor;
import rw.afriteck.pms.web.support.NavItemDef;
import rw.afriteck.pms.web.support.NavSectionDef;

import java.util.List;

@Component
class StockNav implements NavContributor {
    @Override
    public String module() { return "stock"; }

    @Override
    public List<NavSectionDef> sections() {
        return List.of(
                new NavSectionDef("nav.section.stockCatalog", List.of(
                        NavItemDef.of("stockItems", "zmdi zmdi-storage", "/stock/items", Code.CATALOG_VIEW, Code.CATALOG_MANAGE),
                        NavItemDef.of("stockCategories", "zmdi zmdi-label", "/stock/categories", Code.CATALOG_VIEW, Code.CATALOG_MANAGE))),
                new NavSectionDef("nav.section.stockSetup", List.of(
                        NavItemDef.of("stockStores", "zmdi zmdi-store", "/stock/stores", Code.VIEW, Code.STORE_MANAGE))));
    }
}

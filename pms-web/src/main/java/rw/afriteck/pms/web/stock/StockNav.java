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
                new NavSectionDef("nav.section.stockStock", List.of(
                        NavItemDef.of("stockOnHand", "zmdi zmdi-view-list-alt", "/stock/on-hand", Code.VIEW),
                        NavItemDef.of("stockLowStock", "zmdi zmdi-alert-triangle", "/stock/low-stock", Code.VIEW))),
                new NavSectionDef("nav.section.stockOps", List.of(
                        NavItemDef.of("stockNew", "zmdi zmdi-plus-circle", "/stock/new",
                                Code.RECEIPT_POST, Code.TRANSFER_POST, Code.DAMAGE_REPORT_POST, Code.WRITE_OFF_POST,
                                Code.ADJUSTMENT_POST, Code.CONSUMPTION_POST),
                        NavItemDef.of("stockDocuments", "zmdi zmdi-assignment", "/stock/documents", Code.HISTORY_VIEW)
                                .withPrefixes("/stock/documents"),
                        NavItemDef.of("stockMovements", "zmdi zmdi-time-restore", "/stock/movements", Code.HISTORY_VIEW),
                        NavItemDef.of("stockStocktakes", "zmdi zmdi-assignment-check", "/stock/stocktakes",
                                Code.HISTORY_VIEW, Code.STOCKTAKE_COUNT, Code.STOCKTAKE_APPROVE).withPrefixes("/stock/stocktakes"))),
                new NavSectionDef("nav.section.stockCatalog", List.of(
                        NavItemDef.of("stockItems", "zmdi zmdi-storage", "/stock/items", Code.CATALOG_VIEW, Code.CATALOG_MANAGE),
                        NavItemDef.of("stockCategories", "zmdi zmdi-label", "/stock/categories", Code.CATALOG_VIEW, Code.CATALOG_MANAGE),
                        NavItemDef.of("stockUnits", "zmdi zmdi-ruler", "/stock/units", Code.CATALOG_VIEW, Code.CATALOG_MANAGE),
                        NavItemDef.of("stockRecipes", "zmdi zmdi-receipt", "/stock/recipes", Code.CATALOG_VIEW, Code.RECIPE_MANAGE))),
                new NavSectionDef("nav.section.stockSetup", List.of(
                        NavItemDef.of("stockStores", "zmdi zmdi-store", "/stock/stores", Code.VIEW, Code.STORE_MANAGE),
                        NavItemDef.of("stockAssignments", "zmdi zmdi-link", "/stock/assignments", Code.VIEW, Code.STORE_MANAGE))));
    }
}

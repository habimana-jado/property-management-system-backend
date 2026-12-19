package rw.afriteck.pms.web.stock;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import rw.afriteck.pms.stock.api.CatalogSetupApi;
import rw.afriteck.pms.stock.api.StockQueryApi;
import rw.afriteck.pms.stock.api.StructureSetupApi;
import rw.afriteck.pms.stock.api.query.StockOnHandFilter;
import rw.afriteck.pms.stock.web.security.StockPermissions;
import rw.afriteck.pms.web.support.UiUser;

import java.util.List;
import java.util.UUID;

/** Stock on hand and low-stock alerts for the selected branch. */
@Controller
@RequestMapping("/stock")
@RequiredArgsConstructor
class StockOnHandController {

    private static final int PAGE_SIZE = 25;

    private final StockQueryApi queries;
    private final StructureSetupApi structure;
    private final CatalogSetupApi catalog;
    private final UiUser uiUser;

    @GetMapping("/on-hand")
    @PreAuthorize(StockPermissions.Has.VIEW)
    String onHand(@RequestAttribute(StockScopeInterceptor.ATTR) StockScope scope,
                  @RequestParam(required = false) UUID storeId, @RequestParam(required = false) UUID categoryId,
                  @RequestParam(required = false) String q, @RequestParam(defaultValue = "false") boolean includeZero,
                  @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("stockScope", scope);
        model.addAttribute("branchBound", scope.hasBranch());
        model.addAttribute("canHistory", uiUser.has(StockPermissions.Code.HISTORY_VIEW));
        if (scope.hasBranch()) {
            var stores = structure.stores(true);
            UUID chosen = stores.stream().anyMatch(s -> s.id().equals(storeId)) ? storeId : null;   // ignore a foreign id
            var result = queries.stockOnHand(new StockOnHandFilter(chosen, categoryId, blankToNull(q), includeZero), page, PAGE_SIZE);
            model.addAttribute("stores", stores);
            model.addAttribute("categories", catalog.categories(false));
            model.addAttribute("page", StockPaging.view(result, r -> r));
            model.addAttribute("storeId", chosen);
            model.addAttribute("categoryId", categoryId);
            model.addAttribute("q", q);
            model.addAttribute("includeZero", includeZero);
        }
        return "stock/on-hand";
    }

    @GetMapping("/low-stock")
    @PreAuthorize(StockPermissions.Has.VIEW)
    String lowStock(@RequestAttribute(StockScopeInterceptor.ATTR) StockScope scope, Model model) {
        model.addAttribute("stockScope", scope);
        model.addAttribute("branchBound", scope.hasBranch());
        model.addAttribute("alerts", scope.hasBranch() ? queries.lowStock() : List.of());
        return "stock/low-stock";
    }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}

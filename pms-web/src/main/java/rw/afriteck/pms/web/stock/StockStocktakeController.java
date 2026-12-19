package rw.afriteck.pms.web.stock;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.stock.api.CatalogSetupApi;
import rw.afriteck.pms.stock.api.StockQueryApi;
import rw.afriteck.pms.stock.api.StocktakeApi;
import rw.afriteck.pms.stock.api.StructureSetupApi;
import rw.afriteck.pms.stock.api.enums.EStocktakeStatus;
import rw.afriteck.pms.stock.api.query.ItemSearch;
import rw.afriteck.pms.stock.api.query.StocktakeFilter;
import rw.afriteck.pms.stock.web.security.StockPermissions.Code;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.UiUser;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/**
 * Stocktakes: start, count, submit, approve or cancel. While a stocktake is being counted the expected quantities
 * are hidden from the page (a blind count); they appear once it is submitted. Counts are entered in each item's base unit.
 */
@Controller
@RequestMapping("/stock/stocktakes")
@RequiredArgsConstructor
class StockStocktakeController {

    private static final int PAGE_SIZE = 20;
    private static final String VIEW_ANY = "hasAnyAuthority('" + Code.HISTORY_VIEW + "','" + Code.STOCKTAKE_COUNT + "','" + Code.STOCKTAKE_APPROVE + "')";
    private static final String COUNT = "hasAuthority('" + Code.STOCKTAKE_COUNT + "')";
    private static final String APPROVE = "hasAuthority('" + Code.STOCKTAKE_APPROVE + "')";

    private final StocktakeApi stocktakes;
    private final StockQueryApi queries;
    private final StructureSetupApi structure;
    private final CatalogSetupApi catalog;
    private final UiUser uiUser;

    @GetMapping
    @PreAuthorize(VIEW_ANY)
    String list(@RequestAttribute(StockScopeInterceptor.ATTR) StockScope scope, @RequestParam(required = false) UUID storeId,
                @RequestParam(required = false) EStocktakeStatus status, @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("stockScope", scope);
        model.addAttribute("branchBound", scope.hasBranch());
        model.addAttribute("statuses", EStocktakeStatus.values());
        if (scope.hasBranch()) {
            var stores = structure.stores(true);
            UUID chosen = stores.stream().anyMatch(s -> s.id().equals(storeId)) ? storeId : null;
            model.addAttribute("stores", stores);
            model.addAttribute("page", StockPaging.view(queries.stocktakes(new StocktakeFilter(chosen, status), page, PAGE_SIZE), r -> r));
            model.addAttribute("storeId", chosen);
            model.addAttribute("status", status);
        }
        model.addAttribute("canCount", scope.hasBranch() && uiUser.has(Code.STOCKTAKE_COUNT));
        return "stock/stocktakes";
    }

    @PostMapping("/start")
    @PreAuthorize(COUNT)
    String start(@RequestParam UUID storeId, @AuthenticationPrincipal StaffPrincipal me, RedirectAttributes redirect) {
        try {
            UUID id = stocktakes.start(storeId, me.staffId());
            redirect.addFlashAttribute("flash", Flash.success("stock.take.started"));
            return "redirect:/stock/stocktakes/" + id;
        } catch (BusinessException e) {
            redirect.addFlashAttribute("flash", Flash.errorText(e.getMessage()));
            return "redirect:/stock/stocktakes";
        }
    }

    @GetMapping("/{id}")
    @PreAuthorize(VIEW_ANY)
    String detail(@PathVariable UUID id, Model model) {
        var take = queries.stocktake(id);
        model.addAttribute("take", take);
        model.addAttribute("counting", take.status() == EStocktakeStatus.COUNTING);
        model.addAttribute("canCount", uiUser.has(Code.STOCKTAKE_COUNT));
        model.addAttribute("canApprove", uiUser.has(Code.STOCKTAKE_APPROVE));
        model.addAttribute("canHistory", uiUser.has(Code.HISTORY_VIEW));
        if (take.status() == EStocktakeStatus.COUNTING) {
            model.addAttribute("extraItems", ItemOption.all(catalog.searchItems(new ItemSearch(null, null, null, true), 0, 500).items()));
        }
        return "stock/stocktake";
    }

    /** Saves the typed counts: fields named c.&lt;itemId&gt;, plus one optional extra item (extraItemId, extraQty). */
    @PostMapping("/{id}/counts")
    @PreAuthorize(COUNT)
    String counts(@PathVariable UUID id, @RequestParam Map<String, String> params, RedirectAttributes redirect) {
        int saved = 0;
        try {
            for (Map.Entry<String, String> e : params.entrySet()) {
                if (!e.getKey().startsWith("c.") || e.getValue() == null || e.getValue().isBlank()) continue;
                saved += record(id, UUID.fromString(e.getKey().substring(2)), e.getValue());
            }
            String extraItem = params.get("extraItemId");
            String extraQty = params.get("extraQty");
            if (extraItem != null && !extraItem.isBlank() && extraQty != null && !extraQty.isBlank()) {
                saved += record(id, UUID.fromString(extraItem), extraQty);
            }
            redirect.addFlashAttribute("flash", Flash.success("stock.take.counted.saved"));
        } catch (BusinessException | IllegalArgumentException e) {
            redirect.addFlashAttribute("flash", Flash.errorText(saved + " saved before an error: " + e.getMessage()));
        }
        return "redirect:/stock/stocktakes/" + id;
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize(COUNT)
    String submit(@PathVariable UUID id, RedirectAttributes redirect) {
        return act(id, redirect, () -> stocktakes.submit(id), "stock.take.submitted");
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize(APPROVE)
    String approve(@PathVariable UUID id, @AuthenticationPrincipal StaffPrincipal me, RedirectAttributes redirect) {
        try {
            UUID doc = stocktakes.approve(id, me.staffId());
            redirect.addFlashAttribute("flash", Flash.success(doc == null ? "stock.take.approvedNoVariance" : "stock.take.approved"));
        } catch (BusinessException e) {
            redirect.addFlashAttribute("flash", Flash.errorText(e.getMessage()));
        }
        return "redirect:/stock/stocktakes/" + id;
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize(COUNT)
    String cancel(@PathVariable UUID id, RedirectAttributes redirect) {
        return act(id, redirect, () -> stocktakes.cancel(id), "stock.take.cancelled");
    }

    private int record(UUID takeId, UUID itemId, String raw) {
        BigDecimal qty = new BigDecimal(raw.trim());
        stocktakes.recordCount(takeId, itemId, qty, catalog.item(itemId).baseUnitId());
        return 1;
    }

    private String act(UUID id, RedirectAttributes redirect, Runnable action, String successKey) {
        try {
            action.run();
            redirect.addFlashAttribute("flash", Flash.success(successKey));
        } catch (BusinessException e) {
            redirect.addFlashAttribute("flash", Flash.errorText(e.getMessage()));
        }
        return "redirect:/stock/stocktakes/" + id;
    }
}

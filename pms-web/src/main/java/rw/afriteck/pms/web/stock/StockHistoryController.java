package rw.afriteck.pms.web.stock;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import rw.afriteck.pms.stock.api.StockQueryApi;
import rw.afriteck.pms.stock.api.StructureSetupApi;
import rw.afriteck.pms.stock.api.enums.EDocumentStatus;
import rw.afriteck.pms.stock.api.enums.EDocumentType;
import rw.afriteck.pms.stock.api.enums.EMovementType;
import rw.afriteck.pms.stock.api.query.DocumentFilter;
import rw.afriteck.pms.stock.api.query.MovementFilter;
import rw.afriteck.pms.stock.web.security.StockPermissions;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Document and movement history of the selected branch. */
@Controller
@RequestMapping("/stock")
@RequiredArgsConstructor
class StockHistoryController {

    private static final int PAGE_SIZE = 25;

    private final StockQueryApi queries;
    private final StructureSetupApi structure;

    @GetMapping("/documents")
    @PreAuthorize(StockPermissions.Has.HISTORY_VIEW)
    String documents(@RequestAttribute(StockScopeInterceptor.ATTR) StockScope scope,
                     @RequestParam(required = false) UUID storeId, @RequestParam(required = false) EDocumentType type,
                     @RequestParam(required = false) EDocumentStatus status,
                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                     @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("stockScope", scope);
        model.addAttribute("branchBound", scope.hasBranch());
        if (scope.hasBranch()) {
            var stores = structure.stores(true);
            UUID chosen = stores.stream().anyMatch(s -> s.id().equals(storeId)) ? storeId : null;
            var result = queries.documents(new DocumentFilter(chosen, type, status, StockFmt.startOf(from), StockFmt.endOf(to)), page, PAGE_SIZE);
            model.addAttribute("stores", stores);
            model.addAttribute("page", StockPaging.view(result, r -> r));
            model.addAttribute("storeId", chosen);
            model.addAttribute("type", type);
            model.addAttribute("status", status);
            model.addAttribute("from", from);
            model.addAttribute("to", to);
        }
        model.addAttribute("types", EDocumentType.values());
        model.addAttribute("statuses", EDocumentStatus.values());
        return "stock/documents";
    }

    @GetMapping("/documents/{id}")
    @PreAuthorize(StockPermissions.Has.HISTORY_VIEW)
    String document(@PathVariable UUID id, Model model) {
        model.addAttribute("doc", queries.document(id));    // another branch's document looks "not found"
        return "stock/document";
    }

    @GetMapping("/movements")
    @PreAuthorize(StockPermissions.Has.HISTORY_VIEW)
    String movements(@RequestAttribute(StockScopeInterceptor.ATTR) StockScope scope,
                     @RequestParam(required = false) UUID storeId, @RequestParam(required = false) UUID itemId,
                     @RequestParam(required = false) EMovementType type,
                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                     @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                     @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("stockScope", scope);
        model.addAttribute("branchBound", scope.hasBranch());
        if (scope.hasBranch()) {
            var stores = structure.stores(true);
            UUID chosen = stores.stream().anyMatch(s -> s.id().equals(storeId)) ? storeId : null;
            var result = queries.movements(new MovementFilter(chosen, itemId, type == null ? null : Set.of(type),
                    StockFmt.startOf(from), StockFmt.endOf(to), null, null, null), page, PAGE_SIZE);
            model.addAttribute("stores", stores);
            model.addAttribute("page", StockPaging.view(result, r -> r));
            model.addAttribute("storeId", chosen);
            model.addAttribute("itemId", itemId);
            model.addAttribute("type", type);
            model.addAttribute("from", from);
            model.addAttribute("to", to);
        } else {
            model.addAttribute("stores", List.of());
        }
        model.addAttribute("types", EMovementType.values());
        return "stock/movements";
    }
}

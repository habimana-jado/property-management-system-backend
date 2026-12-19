package rw.afriteck.pms.web.stock;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.stock.api.CatalogSetupApi;
import rw.afriteck.pms.stock.api.StockOperations;
import rw.afriteck.pms.stock.api.StructureSetupApi;
import rw.afriteck.pms.stock.api.command.DocumentLineInput;
import rw.afriteck.pms.stock.api.command.SingleStoreDocumentCommand;
import rw.afriteck.pms.stock.api.command.TransferCommand;
import rw.afriteck.pms.stock.api.query.ItemSearch;
import rw.afriteck.pms.stock.api.setup.StoreView;
import rw.afriteck.pms.web.support.Flash;

import java.math.BigDecimal;
import java.util.*;

/**
 * Posting stock documents (receipts, returns, adjustments, write-offs, consumption, transfers).
 * Permissions per kind: see DocKind. Quantities, store rules and stock levels are enforced by the stock services.
 */
@Controller
@RequestMapping("/stock/new")
@RequiredArgsConstructor
class StockPostingController {

    /** Items offered in the line entry. */
    private static final int ITEM_LIMIT = 500;

    private final StockOperations operations;
    private final StructureSetupApi structure;
    private final CatalogSetupApi catalog;
    private final StockDocAccess access;

    @GetMapping
    @PreAuthorize("@stockDocAccess.canPostAny()")
    String index(@RequestAttribute(StockScopeInterceptor.ATTR) StockScope scope, Model model) {
        model.addAttribute("stockScope", scope);
        model.addAttribute("branchBound", scope.hasBranch());
        model.addAttribute("kinds", Arrays.stream(DocKind.values()).filter(access::canPost).toList());
        return "stock/new";
    }

    @GetMapping("/{kind}")
    @PreAuthorize("@stockDocAccess.canPost(#kind)")
    String form(@PathVariable DocKind kind, @RequestAttribute(StockScopeInterceptor.ATTR) StockScope scope, Model model) {
        formModel(model, kind, scope, new StockDocForm());
        return "stock/doc-form";
    }

    @PostMapping("/{kind}")
    @PreAuthorize("@stockDocAccess.canPost(#kind)")
    String post(@PathVariable DocKind kind, @RequestAttribute(StockScopeInterceptor.ATTR) StockScope scope,
                @AuthenticationPrincipal StaffPrincipal me, @Valid @ModelAttribute("form") StockDocForm form,
                BindingResult result, Model model, RedirectAttributes redirect) {
        form.getLines().removeIf(l -> l == null || (l.getItemId() == null && l.getQuantity() == null));   // blank rows
        validate(kind, form, result);
        if (!result.hasErrors()) {
            try {
                List<DocumentLineInput> lines = form.getLines().stream()
                        .map(l -> new DocumentLineInput(l.getItemId(), l.getQuantity(), l.getUnitId())).toList();
                String note = blankToNull(form.getNote());
                UUID id = kind.isTransfer()
                        ? operations.transfer(new TransferCommand(form.getStoreId(), form.getToStoreId(), kind.purpose(),
                                note, lines, me.staffId()))
                        : operations.postDocument(new SingleStoreDocumentCommand(kind.documentType(), form.getStoreId(),
                                kind.isSupplier() ? blankToNull(form.getSupplierName()) : null,
                                blankToNull(form.getExternalReference()), note, lines, me.staffId()));
                redirect.addFlashAttribute("flash", Flash.success("stock.doc.posted"));
                return "redirect:/stock/documents/" + id;
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        formModel(model, kind, scope, form);
        return "stock/doc-form";
    }

    private void validate(DocKind kind, StockDocForm form, BindingResult result) {
        if (form.getStoreId() == null) result.rejectValue("storeId", "stock.doc.required", "Choose a store");
        if (kind.isTransfer() && form.getToStoreId() == null) result.rejectValue("toStoreId", "stock.doc.required", "Choose a store");
        if (kind.isNoteRequired() && (form.getNote() == null || form.getNote().isBlank())) {
            result.rejectValue("note", "stock.doc.required", "A reason is required");
        }
        if (form.getLines().isEmpty()) {
            result.reject("stock.doc.noLines", "Add at least one line");
            return;
        }
        for (StockLineForm l : form.getLines()) {
            BigDecimal q = l.getQuantity();
            if (l.getItemId() == null || l.getUnitId() == null || q == null || q.signum() == 0
                    || (!kind.isSigned() && q.signum() < 0)) {
                result.reject("stock.doc.badLine", "Every line needs an item, a unit and a quantity" + (kind.isSigned() ? "" : " above zero"));
                return;
            }
        }
    }

    private void formModel(Model model, DocKind kind, StockScope scope, StockDocForm form) {
        model.addAttribute("kind", kind);
        model.addAttribute("form", form);
        model.addAttribute("stockScope", scope);
        model.addAttribute("branchBound", scope.hasBranch());
        if (!scope.hasBranch()) return;
        List<StoreView> stores = structure.stores(false);
        model.addAttribute("fromStores", stores.stream().filter(s -> kind.fromTypes().contains(s.storeType())).toList());
        model.addAttribute("toStores", stores.stream().filter(s -> kind.toTypes().contains(s.storeType())).toList());
        List<ItemOption> items = ItemOption.all(catalog.searchItems(new ItemSearch(null, null, null, true), 0, ITEM_LIMIT).items());
        model.addAttribute("items", items);
        Map<UUID, ItemOption> byId = new HashMap<>();
        items.forEach(i -> byId.put(i.id(), i));
        List<StockLineRow> rows = new ArrayList<>();
        for (StockLineForm l : form.getLines()) {          // lines kept after a failed post
            ItemOption o = byId.get(l.getItemId());
            if (o != null) rows.add(new StockLineRow(o.id(), o.label(), l.getQuantity(), l.getUnitId(), o.unitCode(l.getUnitId())));
        }
        model.addAttribute("rows", rows);
    }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}

package rw.afriteck.pms.web.pos;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rw.afriteck.pms.common.enums.EPaymentMethod;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.credit.security.CreditPermissions;
import rw.afriteck.pms.pos.dtos.*;
import rw.afriteck.pms.pos.enums.ESaleStatus;
import rw.afriteck.pms.pos.security.PosPermissions;
import rw.afriteck.pms.pos.service.POSProductCategoryService;
import rw.afriteck.pms.pos.service.POSProductService;
import rw.afriteck.pms.pos.service.POSSaleService;
import rw.afriteck.pms.pos.service.POSTerminalService;
import rw.afriteck.pms.property.service.HotelService;
import rw.afriteck.pms.web.support.DiscountForm;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.Htmx;
import rw.afriteck.pms.web.support.PageView;
import rw.afriteck.pms.web.support.UiUser;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * One sale: the selling screen (product grid + cart), hold / resume / cancel, payment, and the receipt.
 * <p>
 * Every handler delegates to {@code POSSaleService}, which owns the rules (draft only, open shift, exact tender,
 * credit limit, stock) and checks the branch. The cart is an htmx fragment: each button is a form with
 * {@code th:action} plus {@code th:hx-post} (see pitfall 23), so the CSRF field always goes with it; without htmx the
 * same forms fall back to a redirect.
 */
@Controller
@RequestMapping("/pos")
@RequiredArgsConstructor
class SaleController {

    private static final int PAGE_SIZE = 24;
    private static final int DEFAULT_CREDIT_DAYS = 30;
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final POSSaleService sales;
    private final POSTerminalService terminals;
    private final POSProductService products;
    private final POSProductCategoryService categories;
    private final HotelService hotels;
    private final StaffNames staffNames;
    private final UiUser uiUser;

    // ------------------------------------------------------------------ the selling screen

    @GetMapping("/sales/{saleId}")
    @PreAuthorize(PosAccess.SALE_ANY)
    String view(@PathVariable UUID saleId, Model model) {
        POSSaleResponse sale = sales.findById(saleId);                       // branch-checked
        if (sale.status() != ESaleStatus.DRAFT && sale.status() != ESaleStatus.HELD) {
            return "redirect:/pos/sales/" + saleId + "/receipt";
        }
        POSTerminalResponse terminal = terminals.findById(sale.terminalId());
        boolean editable = sale.status() == ESaleStatus.DRAFT && uiUser.has(PosPermissions.Code.SALE_CREATE);

        model.addAttribute("sale", sale);
        model.addAttribute("terminal", terminal);
        model.addAttribute("editable", editable);
        model.addAttribute("canCancel", uiUser.has(PosPermissions.Code.SALE_CANCEL));
        model.addAttribute("canSell", uiUser.has(PosPermissions.Code.SALE_CREATE));
        model.addAttribute("canDiscount", editable && uiUser.has(PosPermissions.Code.SALE_DISCOUNT));
        model.addAttribute("discount", sale.discountTotal().signum() > 0 ? sales.discountOf(saleId) : null);
        model.addAttribute("cashierName", staffNames.forBranch(terminal.hotelBranchId()).getOrDefault(sale.cashierId(), "-"));
        if (editable) {
            model.addAttribute("categories", activeCategories(terminal.hotelBranchId()));
            fillProducts(model, terminal.hotelBranchId(), null, null, 0);
            model.addAttribute("paymentMethods", EPaymentMethod.values());
            model.addAttribute("canCredit", uiUser.has(PosPermissions.Code.SALE_CREATE) && uiUser.has(CreditPermissions.Code.GRANT));
            model.addAttribute("defaultDue", LocalDate.now().plusDays(DEFAULT_CREDIT_DAYS));
            model.addAttribute("canNewCustomer", uiUser.has(CreditPermissions.Code.CUSTOMER_MANAGE));
        }
        return "pos/sell";
    }

    /** The product grid (category and search filters, paging) as an htmx fragment. */
    @GetMapping("/sales/{saleId}/products")
    @PreAuthorize(PosPermissions.Has.SALE_CREATE)
    String productGrid(@PathVariable UUID saleId, @RequestParam(required = false) UUID categoryId,
                    @RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page, Model model) {
        POSSaleResponse sale = sales.findById(saleId);
        UUID branchId = terminals.findById(sale.terminalId()).hotelBranchId();
        model.addAttribute("sale", sale);
        fillProducts(model, branchId, categoryId, q, page);
        return "pos/sell :: products";
    }

    // ------------------------------------------------------------------ the cart

    @PostMapping("/sales/{saleId}/items")
    @PreAuthorize(PosPermissions.Has.SALE_CREATE)
    String addItem(@PathVariable UUID saleId, @RequestParam UUID productId,
                   @RequestParam(defaultValue = "1") int quantity, HttpServletRequest req, Model model) {
        return cart(saleId, sales.addItem(saleId, new AddSaleItemRequest(productId, Math.max(1, quantity))), req, model);
    }

    /** Barcode scanner / SKU box: exact match on barcode, then SKU. */
    @PostMapping("/sales/{saleId}/scan")
    @PreAuthorize(PosPermissions.Has.SALE_CREATE)
    String scan(@PathVariable UUID saleId, @RequestParam String code, HttpServletRequest req, Model model) {
        POSSaleResponse sale = sales.findById(saleId);
        UUID branchId = terminals.findById(sale.terminalId()).hotelBranchId();
        POSProductResponse product = products.findActiveByCode(branchId, code)
                .orElseThrow(() -> new BusinessRuleViolationException("PRODUCT_NOT_FOUND",
                        "No active product has the barcode or SKU \"" + code.trim() + "\""));
        return cart(saleId, sales.addItem(saleId, new AddSaleItemRequest(product.id(), 1)), req, model);
    }

    @PostMapping("/sales/{saleId}/items/{itemId}/quantity")
    @PreAuthorize(PosPermissions.Has.SALE_CREATE)
    String setQuantity(@PathVariable UUID saleId, @PathVariable UUID itemId, @RequestParam int quantity,
                       HttpServletRequest req, Model model) {
        POSSaleResponse updated = quantity < 1
                ? sales.removeItem(saleId, itemId)
                : sales.updateItemQuantity(saleId, itemId, new UpdateSaleItemQuantityRequest(quantity));
        return cart(saleId, updated, req, model);
    }

    @PostMapping("/sales/{saleId}/items/{itemId}/remove")
    @PreAuthorize(PosPermissions.Has.SALE_CREATE)
    String removeItem(@PathVariable UUID saleId, @PathVariable UUID itemId, HttpServletRequest req, Model model) {
        return cart(saleId, sales.removeItem(saleId, itemId), req, model);
    }

    // ------------------------------------------------------------------ hold / resume / cancel

    /** A whole-sale discount (percent or amount) with a reason, while the sale is still in the cart. */
    @PostMapping("/sales/{saleId}/discount")
    @PreAuthorize(PosPermissions.Has.SALE_DISCOUNT)
    String discount(@PathVariable UUID saleId, @Valid @ModelAttribute DiscountForm form, BindingResult result,
                    RedirectAttributes ra) {
        if (result.hasErrors()) {
            return flash(ra, Flash.error("pos.discount.invalid"), "/pos/sales/" + saleId);
        }
        return act(ra, "pos.discount.applied", "/pos/sales/" + saleId, () -> sales.applyDiscount(saleId, form.toRequest()), "/pos/sales/" + saleId);
    }

    @PostMapping("/sales/{saleId}/discount/remove")
    @PreAuthorize(PosPermissions.Has.SALE_DISCOUNT)
    String removeDiscount(@PathVariable UUID saleId, RedirectAttributes ra) {
        return act(ra, "pos.discount.removed", "/pos/sales/" + saleId, () -> sales.removeDiscount(saleId), "/pos/sales/" + saleId);
    }

    @PostMapping("/sales/{saleId}/hold")
    @PreAuthorize(PosPermissions.Has.SALE_CREATE)
    String hold(@PathVariable UUID saleId, RedirectAttributes ra) {
        return act(ra, "pos.sale.held", "/pos/register", () -> sales.hold(saleId), "/pos/sales/" + saleId);
    }

    @PostMapping("/sales/{saleId}/resume")
    @PreAuthorize(PosPermissions.Has.SALE_CREATE)
    String resume(@PathVariable UUID saleId, RedirectAttributes ra) {
        return act(ra, "pos.sale.resumed", "/pos/sales/" + saleId, () -> sales.resume(saleId), "/pos/register");
    }

    /** {@code next=sales} returns to the sales list (cancelling from there), anything else to the register. */
    @PostMapping("/sales/{saleId}/cancel")
    @PreAuthorize(PosPermissions.Has.SALE_CANCEL)
    String cancel(@PathVariable UUID saleId, @RequestParam(required = false) String next, RedirectAttributes ra) {
        String back = "sales".equals(next) ? "/pos/sales" : "/pos/register";
        return act(ra, "pos.sale.cancelled", back, () -> sales.cancel(saleId), back);
    }

    // ------------------------------------------------------------------ payment

    @PostMapping("/sales/{saleId}/pay")
    @PreAuthorize(PosPermissions.Has.SALE_CREATE)
    String pay(@PathVariable UUID saleId, @Valid @ModelAttribute PayForm form, BindingResult result,
               RedirectAttributes ra) {
        List<TenderRequest> tenders = form.tenderRequests();
        if (result.hasErrors() || tenders.isEmpty()) {
            return flash(ra, Flash.error("pos.pay.invalid"), "/pos/sales/" + saleId);
        }
        try {
            POSSaleResponse done = sales.complete(saleId, new CompleteSaleRequest(tenders));
            return flash(ra, Flash.success("pos.sale.completed", done.saleNumber()), "/pos/sales/" + saleId + "/receipt");
        } catch (BusinessException e) {
            return flash(ra, Flash.errorText(e.getMessage()), "/pos/sales/" + saleId);
        }
    }

    @PostMapping("/sales/{saleId}/pay-credit")
    @PreAuthorize(PosPermissions.Has.COMPLETE_ON_CREDIT)
    String payOnCredit(@PathVariable UUID saleId, @Valid @ModelAttribute CreditPayForm form, BindingResult result,
                       RedirectAttributes ra) {
        if (result.hasErrors()) {
            return flash(ra, Flash.error("pos.credit.invalid"), "/pos/sales/" + saleId);
        }
        try {
            POSCreditSaleResponse done = sales.completeOnCredit(saleId,
                    new CompleteSaleOnCreditRequest(form.getCustomerId(), form.getDueDate(), form.tenderRequests()));
            ra.addFlashAttribute("receivable", done.receivable());
            return flash(ra, Flash.success("pos.sale.onCredit", done.sale().saleNumber()), "/pos/sales/" + saleId + "/receipt");
        } catch (BusinessException e) {
            return flash(ra, Flash.errorText(e.getMessage()), "/pos/sales/" + saleId);
        }
    }

    // ------------------------------------------------------------------ receipt

    @GetMapping("/sales/{saleId}/receipt")
    @PreAuthorize(PosAccess.SALE_ANY)
    String receipt(@PathVariable UUID saleId, Model model) {
        POSSaleResponse sale = sales.findById(saleId);
        if (sale.status() == ESaleStatus.DRAFT || sale.status() == ESaleStatus.HELD) {
            return "redirect:/pos/sales/" + saleId;
        }
        POSTerminalResponse terminal = terminals.findById(sale.terminalId());
        model.addAttribute("sale", sale);
        model.addAttribute("payments", sales.paymentsOf(saleId));
        model.addAttribute("discount", sale.discountTotal().signum() > 0 ? sales.discountOf(saleId) : null);
        model.addAttribute("terminal", terminal);
        model.addAttribute("hotelName", hotels.findCurrent().hotelName());
        model.addAttribute("cashierName", staffNames.forBranch(terminal.hotelBranchId()).getOrDefault(sale.cashierId(), "-"));
        model.addAttribute("stamp", (sale.completedAt() == null ? LocalDateTime.now() : sale.completedAt()).format(STAMP));
        model.addAttribute("canSell", uiUser.has(PosPermissions.Code.SALE_CREATE));
        model.addAttribute("canSeeSales", uiUser.has(PosPermissions.Code.SALE_VIEW));
        return "pos/receipt";
    }

    // ------------------------------------------------------------------ helpers

    private String cart(UUID saleId, POSSaleResponse sale, HttpServletRequest req, Model model) {
        if (Htmx.isFragmentRequest(req)) {
            model.addAttribute("sale", sale);
            model.addAttribute("editable", sale.status() == ESaleStatus.DRAFT);
            model.addAttribute("canCancel", uiUser.has(PosPermissions.Code.SALE_CANCEL));
            model.addAttribute("canSell", true);
            model.addAttribute("canDiscount", sale.status() == ESaleStatus.DRAFT && uiUser.has(PosPermissions.Code.SALE_DISCOUNT));
            model.addAttribute("discount", sale.discountTotal().signum() > 0 ? sales.discountOf(saleId) : null);
            return "pos/sell :: cart";
        }
        return "redirect:/pos/sales/" + saleId;
    }

    private void fillProducts(Model model, UUID branchId, UUID categoryId, String q, int page) {
        var result = products.page(branchId, categoryId, q, ERecordStatus.ACTIVE,
                PageRequest.of(Math.max(0, page), PAGE_SIZE, Sort.by("name")));
        model.addAttribute("productPage", PageView.of(result, p -> p));
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("q", q);
    }

    private List<POSProductCategoryResponse> activeCategories(UUID branchId) {
        return categories.findByHotelBranch(branchId).stream()
                .filter(c -> c.status() == ERecordStatus.ACTIVE)
                .sorted(Comparator.comparing(POSProductCategoryResponse::categoryName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private String act(RedirectAttributes ra, String okKey, String okTo, Runnable call, String failTo) {
        try {
            call.run();
            return flash(ra, Flash.success(okKey), okTo);
        } catch (BusinessException e) {
            return flash(ra, Flash.errorText(e.getMessage()), failTo);
        }
    }

    private static String flash(RedirectAttributes ra, Flash flash, String to) {
        ra.addFlashAttribute("flash", flash);
        return "redirect:" + to;
    }
}

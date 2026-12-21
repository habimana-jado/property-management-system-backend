package rw.afriteck.pms.web.expense;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.common.enums.EPaymentMethod;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.expense.dtos.*;
import rw.afriteck.pms.expense.enums.EVendorBillStatus;
import rw.afriteck.pms.expense.security.ExpensePermissions;
import rw.afriteck.pms.expense.service.ExpenseCategoryService;
import rw.afriteck.pms.expense.service.VendorBillService;
import rw.afriteck.pms.expense.service.VendorService;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.PageView;
import rw.afriteck.pms.web.support.UiUser;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Vendor bills: list, record, view, pay, void a payment, cancel. The services own the rules (no overpayment, one
 * invoice number per vendor, cancel only when unpaid, branch scope); this controller adds the permission checks and
 * turns a broken rule into a message. Corrections are "cancel and enter again": a bill is never edited.
 */
@Controller
@RequestMapping("/expense/bills")
@RequiredArgsConstructor
class BillController {

    private static final int PAGE_SIZE = 20;

    private final VendorBillService bills;
    private final VendorService vendors;
    private final ExpenseCategoryService categories;
    private final ExpenseScope scope;
    private final UiUser uiUser;

    // ------------------------------------------------------------------ list

    @GetMapping
    @PreAuthorize(ExpensePermissions.Has.BILL_VIEW)
    String list(@AuthenticationPrincipal StaffPrincipal me,
                @RequestParam(required = false) EVendorBillStatus status, @RequestParam(required = false) UUID vendorId,
                @RequestParam(required = false) UUID branchId,
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                @RequestParam(defaultValue = "false") boolean overdueOnly,
                @RequestParam(defaultValue = "0") int page, Model model) {
        var result = bills.list(new BillFilter(status, vendorId, branchId, from, to, overdueOnly),
                PageRequest.of(Math.max(0, page), PAGE_SIZE,
                        Sort.by(Sort.Direction.DESC, "billDate").and(Sort.by(Sort.Direction.DESC, "createdAt"))));
        ExpenseScope.Scope s = scope.resolve(me);
        model.addAttribute("page", PageView.of(result, r -> r));
        model.addAttribute("scope", s);
        model.addAttribute("statuses", EVendorBillStatus.values());
        model.addAttribute("status", status);
        model.addAttribute("vendorId", vendorId);
        vendorChoices(model, vendorId);
        model.addAttribute("branchId", branchId);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        model.addAttribute("overdueOnly", overdueOnly);
        model.addAttribute("canRecord", uiUser.has(ExpensePermissions.Code.BILL_RECORD));
        return "expense/bills";
    }

    // ------------------------------------------------------------------ record a bill

    @GetMapping("/new")
    @PreAuthorize(ExpensePermissions.Has.BILL_RECORD)
    String newForm(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID vendorId, Model model) {
        BillForm form = new BillForm();
        form.setVendorId(vendorId);
        formModel(model, me, form);
        return "expense/bill-form";
    }

    @PostMapping
    @PreAuthorize(ExpensePermissions.Has.BILL_RECORD)
    String create(@AuthenticationPrincipal StaffPrincipal me, @Valid @ModelAttribute("form") BillForm form,
                  BindingResult result, Model model, RedirectAttributes ra) {
        List<BillForm.Line> started = form.startedLines();
        if (started.isEmpty()) {
            result.reject("expense.lines.required", "Add at least one line");
        }
        for (int i = 0; i < started.size(); i++) {
            if (!started.get(i).complete()) {
                result.reject("expense.line.incomplete", new Object[]{i + 1},
                        "Line " + (i + 1) + " needs a description, a category, a quantity and a price");
            }
        }
        boolean canPay = uiUser.has(ExpensePermissions.Code.PAYMENT_RECORD);
        if (form.isPayNow() && !canPay) {
            result.reject("expense.pay.notAllowed", "You may not record payments");
        }
        if (form.getDueDate() != null && form.getBillDate() != null && form.getDueDate().isBefore(form.getBillDate())) {
            result.rejectValue("dueDate", "expense.dueDate.before", "The due date cannot be before the bill date");
        }

        if (!result.hasErrors()) {
            try {
                VendorBillResponse created = bills.create(toRequest(form, started, canPay));
                ra.addFlashAttribute("flash", Flash.success("expense.bill.created", created.vendorName()));
                return "redirect:/expense/bills/" + created.id();
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        formModel(model, me, form);
        return "expense/bill-form";
    }

    // ------------------------------------------------------------------ one bill

    @GetMapping("/{id}")
    @PreAuthorize(ExpensePermissions.Has.BILL_VIEW)
    String detail(@AuthenticationPrincipal StaffPrincipal me, @PathVariable UUID id, Model model) {
        VendorBillResponse bill = bills.get(id);
        boolean open = bill.status() == EVendorBillStatus.UNPAID || bill.status() == EVendorBillStatus.PARTIALLY_PAID;
        ExpenseScope.Scope s = scope.resolve(me);

        model.addAttribute("bill", bill);
        model.addAttribute("branchName", bill.branchId() == null ? null : s.nameOf(bill.branchId()));
        model.addAttribute("canPay", open && uiUser.has(ExpensePermissions.Code.PAYMENT_RECORD));
        model.addAttribute("canVoid", bill.status() != EVendorBillStatus.CANCELLED && uiUser.has(ExpensePermissions.Code.PAYMENT_VOID));
        model.addAttribute("canCancel", bill.status() == EVendorBillStatus.UNPAID && bill.amountPaid().signum() == 0
                && uiUser.has(ExpensePermissions.Code.BILL_CANCEL));
        model.addAttribute("methods", EPaymentMethod.values());
        model.addAttribute("today", LocalDate.now());
        return "expense/bill";
    }

    @PostMapping("/{id}/payments")
    @PreAuthorize(ExpensePermissions.Has.PAYMENT_RECORD)
    String pay(@PathVariable UUID id, @Valid @ModelAttribute PaymentForm form, BindingResult result, RedirectAttributes ra) {
        if (result.hasErrors()) {
            return back(ra, id, Flash.error("expense.pay.invalid"));
        }
        try {
            bills.recordPayment(id, new RecordVendorPaymentRequest(form.getAmount(), form.getMethod(),
                    blankToNull(form.getReference()), form.getPaidOn()));
            return back(ra, id, Flash.success("expense.pay.done"));
        } catch (BusinessException e) {
            return back(ra, id, Flash.errorText(e.getMessage()));
        }
    }

    @PostMapping("/{id}/payments/{paymentId}/void")
    @PreAuthorize(ExpensePermissions.Has.PAYMENT_VOID)
    String voidPayment(@PathVariable UUID id, @PathVariable UUID paymentId,
                       @Valid @ModelAttribute ReasonForm form, BindingResult result, RedirectAttributes ra) {
        if (result.hasErrors()) {
            return back(ra, id, Flash.error("expense.reason.required"));
        }
        try {
            bills.voidPayment(id, paymentId, form.getReason());
            return back(ra, id, Flash.success("expense.void.done"));
        } catch (BusinessException e) {
            return back(ra, id, Flash.errorText(e.getMessage()));
        }
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize(ExpensePermissions.Has.BILL_CANCEL)
    String cancel(@PathVariable UUID id, @Valid @ModelAttribute ReasonForm form, BindingResult result, RedirectAttributes ra) {
        if (result.hasErrors()) {
            return back(ra, id, Flash.error("expense.reason.required"));
        }
        try {
            bills.cancel(id, form.getReason());
            return back(ra, id, Flash.success("expense.cancel.done"));
        } catch (BusinessException e) {
            return back(ra, id, Flash.errorText(e.getMessage()));
        }
    }

    // ------------------------------------------------------------------ helpers

    private CreateVendorBillRequest toRequest(BillForm form, List<BillForm.Line> started, boolean canPay) {
        List<VendorBillLineRequest> lines = started.stream()
                .map(l -> new VendorBillLineRequest(l.getDescription().trim(), l.getCategoryId(), l.getQuantity(), l.getUnitPrice()))
                .toList();

        RecordVendorPaymentRequest payNow = null;
        if (form.isPayNow() && canPay) {
            BigDecimal total = lines.stream()
                    .map(l -> l.quantity().multiply(l.unitPrice()).setScale(2, RoundingMode.HALF_UP))
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .add(form.getTaxAmount() == null ? BigDecimal.ZERO : form.getTaxAmount());
            BigDecimal amount = form.getPayAmount() != null ? form.getPayAmount() : total;      // empty = pay in full
            payNow = new RecordVendorPaymentRequest(amount, form.getPayMethod() == null ? EPaymentMethod.CASH : form.getPayMethod(),
                    blankToNull(form.getPayReference()), form.getPaidOn());
        }
        return new CreateVendorBillRequest(form.getVendorId(), blankToNull(form.getBranchId()), blankToNull(form.getVendorInvoiceNo()),
                form.getBillDate(), form.getDueDate(), form.getTaxAmount(), blankToNull(form.getNotes()), null, lines, payNow);
    }

    private void formModel(Model model, StaffPrincipal me, BillForm form) {
        model.addAttribute("form", form);
        model.addAttribute("scope", scope.resolve(me));
        model.addAttribute("categories", categories.list(true));
        model.addAttribute("methods", EPaymentMethod.values());
        model.addAttribute("canPayNow", uiUser.has(ExpensePermissions.Code.PAYMENT_RECORD));
        vendorChoices(model, form.getVendorId());
    }

    /** The first vendors are offered right away; the search box only narrows them. A selected vendor outside them is kept. */
    private void vendorChoices(Model model, UUID selected) {
        var choices = vendors.search(null);
        model.addAttribute("vendorChoices", choices);
        model.addAttribute("vendorLabel", vendorName(selected));
        model.addAttribute("vendorListed", selected == null || choices.stream().anyMatch(o -> o.id().equals(selected)));
    }

    private String vendorName(UUID vendorId) {
        if (vendorId == null) return null;
        try {
            return vendors.get(vendorId).name();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String back(RedirectAttributes ra, UUID id, Flash flash) {
        ra.addFlashAttribute("flash", flash);
        return "redirect:/expense/bills/" + id;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static UUID blankToNull(UUID id) {
        return id;
    }
}

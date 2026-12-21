package rw.afriteck.pms.web.credit;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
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
import rw.afriteck.pms.credit.dtos.CreateCreditCustomerRequest;
import rw.afriteck.pms.credit.dtos.CreditCustomerResponse;
import rw.afriteck.pms.credit.dtos.ReceivableResponse;
import rw.afriteck.pms.credit.dtos.RepayDebtRequest;
import rw.afriteck.pms.credit.dtos.RepayDebtResponse;
import rw.afriteck.pms.credit.dtos.UpdateCreditCustomerRequest;
import rw.afriteck.pms.credit.dtos.WriteOffRequest;
import rw.afriteck.pms.credit.enums.EReceivableStatus;
import rw.afriteck.pms.credit.security.CreditPermissions;
import rw.afriteck.pms.credit.service.CreditCustomerService;
import rw.afriteck.pms.credit.service.CreditService;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.PageView;
import rw.afriteck.pms.web.support.UiUser;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Credit customers, their debts, repayments and write-offs. The credit services own every rule (limits, oldest-first
 * allocation, locks); the controller adds the permission and turns a rule violation into a message on the page.
 * Customers belong to the hotel, not to a branch.
 */
@Controller
@RequestMapping("/credit")
@RequiredArgsConstructor
class CreditCustomerController {

    private static final int PAGE_SIZE = 20;
    private static final int PICKER_SIZE = 30;
    private static final String PICKER_ACCESS =
            "hasAnyAuthority('" + CreditPermissions.Code.GRANT + "','" + CreditPermissions.Code.CUSTOMER_VIEW + "')";

    private final CreditCustomerService customers;
    private final CreditService credit;
    private final UiUser uiUser;

    // ------------------------------------------------------------------ list, create, edit

    @GetMapping("/customers")
    @PreAuthorize(CreditPermissions.Has.CUSTOMER_VIEW)
    String list(@RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page, Model model) {
        var result = customers.search(q, PageRequest.of(Math.max(0, page), PAGE_SIZE));
        model.addAttribute("page", PageView.of(result, c -> c));
        model.addAttribute("q", q);
        model.addAttribute("canManage", uiUser.has(CreditPermissions.Code.CUSTOMER_MANAGE));
        return "credit/customers";
    }

    @GetMapping("/customers/new")
    @PreAuthorize(CreditPermissions.Has.CUSTOMER_MANAGE)
    String newForm(Model model) {
        formModel(model, new CustomerForm(), null);
        return "credit/customer-form";
    }

    @PostMapping("/customers")
    @PreAuthorize(CreditPermissions.Has.CUSTOMER_MANAGE)
    String create(@Valid @ModelAttribute("form") CustomerForm form, BindingResult result, Model model, RedirectAttributes ra) {
        if (form.getPhoneNumber() == null || form.getPhoneNumber().isBlank()) {
            result.rejectValue("phoneNumber", "credit.phone.required", "Enter a phone number");
        }
        if (!result.hasErrors()) {
            try {
                CreditCustomerResponse created = customers.create(
                        new CreateCreditCustomerRequest(form.getFullName(), form.getPhoneNumber(), form.getCreditLimit()));
                ra.addFlashAttribute("flash", Flash.success("credit.customer.created", created.fullName()));
                return "redirect:/credit/customers/" + created.id();
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        formModel(model, form, null);
        return "credit/customer-form";
    }

    @GetMapping("/customers/{id}/edit")
    @PreAuthorize(CreditPermissions.Has.CUSTOMER_MANAGE)
    String editForm(@PathVariable UUID id, Model model) {
        CreditCustomerResponse c = customers.get(id);
        CustomerForm form = new CustomerForm();
        form.setFullName(c.fullName());
        form.setPhoneNumber(c.phoneNumber());
        form.setCreditLimit(c.creditLimit());
        form.setCreditAllowed(c.creditAllowed());
        formModel(model, form, c);
        return "credit/customer-form";
    }

    @PostMapping("/customers/{id}")
    @PreAuthorize(CreditPermissions.Has.CUSTOMER_MANAGE)
    String update(@PathVariable UUID id, @Valid @ModelAttribute("form") CustomerForm form, BindingResult result,
                  Model model, RedirectAttributes ra) {
        CreditCustomerResponse current = customers.get(id);
        if (!result.hasErrors()) {
            try {
                customers.update(id, new UpdateCreditCustomerRequest(form.getFullName(), form.getCreditLimit(), form.isCreditAllowed()));
                ra.addFlashAttribute("flash", Flash.success("common.saved"));
                return "redirect:/credit/customers/" + id;
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        form.setPhoneNumber(current.phoneNumber());
        formModel(model, form, current);
        return "credit/customer-form";
    }

    private void formModel(Model model, CustomerForm form, CreditCustomerResponse editing) {
        model.addAttribute("form", form);
        model.addAttribute("customer", editing);
        model.addAttribute("editing", editing != null);
    }

    // ------------------------------------------------------------------ one customer: debts, repayment

    @GetMapping("/customers/{id}")
    @PreAuthorize(CreditPermissions.Has.CUSTOMER_VIEW)
    String detail(@PathVariable UUID id, @RequestParam(defaultValue = "false") boolean all, Model model) {
        CreditCustomerResponse c = customers.get(id);
        boolean canSeeDebts = uiUser.has(CreditPermissions.Code.RECEIVABLE_VIEW);
        List<ReceivableResponse> debts = canSeeDebts ? (all ? credit.listAll(id) : credit.listOutstanding(id)) : List.of();
        model.addAttribute("customer", c);
        model.addAttribute("debts", debts);
        model.addAttribute("showAll", all);
        model.addAttribute("canSeeDebts", canSeeDebts);
        model.addAttribute("canManage", uiUser.has(CreditPermissions.Code.CUSTOMER_MANAGE));
        model.addAttribute("canRepay", uiUser.has(CreditPermissions.Code.REPAY) && c.outstandingBalance().signum() > 0);
        model.addAttribute("canWriteOff", uiUser.has(CreditPermissions.Code.WRITE_OFF));
        model.addAttribute("methods", EPaymentMethod.values());
        if (!model.containsAttribute("repayForm")) model.addAttribute("repayForm", new RepayForm());
        return "credit/customer";
    }

    @PostMapping("/customers/{id}/repayments")
    @PreAuthorize(CreditPermissions.Has.REPAY)
    String repay(@PathVariable UUID id, @Valid @ModelAttribute("repayForm") RepayForm form, BindingResult result,
                 RedirectAttributes ra) {
        if (result.hasErrors()) {
            ra.addFlashAttribute("flash", Flash.error("credit.repay.invalid"));
            return "redirect:/credit/customers/" + id;
        }
        try {
            RepayDebtResponse done = credit.repay(id, new RepayDebtRequest(form.getAmount(), form.getMethod(), blankToNull(form.getReference())));
            ra.addFlashAttribute("flash", Flash.success("credit.repay.done", money(done.totalApplied()),
                    money(done.customerOutstandingBalance())));
        } catch (BusinessException e) {
            ra.addFlashAttribute("flash", Flash.errorText(e.getMessage()));
        }
        return "redirect:/credit/customers/" + id;
    }

    // ------------------------------------------------------------------ write-off

    @GetMapping("/customers/{id}/receivables/{receivableId}/write-off")
    @PreAuthorize(CreditPermissions.Has.WRITE_OFF)
    String writeOffForm(@PathVariable UUID id, @PathVariable UUID receivableId, Model model) {
        model.addAttribute("customer", customers.get(id));
        model.addAttribute("debt", activeDebt(id, receivableId));
        model.addAttribute("form", new WriteOffForm());
        return "credit/write-off";
    }

    @PostMapping("/customers/{id}/receivables/{receivableId}/write-off")
    @PreAuthorize(CreditPermissions.Has.WRITE_OFF)
    String writeOff(@PathVariable UUID id, @PathVariable UUID receivableId, @Valid @ModelAttribute("form") WriteOffForm form,
                    BindingResult result, @AuthenticationPrincipal StaffPrincipal me, Model model, RedirectAttributes ra) {
        ReceivableResponse debt = activeDebt(id, receivableId);
        if (!result.hasErrors()) {
            try {
                credit.writeOff(receivableId, new WriteOffRequest(form.getReason(), me.username()));
                ra.addFlashAttribute("flash", Flash.success("credit.writeoff.done"));
                return "redirect:/credit/customers/" + id;
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        model.addAttribute("customer", customers.get(id));
        model.addAttribute("debt", debt);
        return "credit/write-off";
    }

    /** The debt must belong to the customer in the path and still be open; anything else looks like "not found". */
    private ReceivableResponse activeDebt(UUID customerId, UUID receivableId) {
        return credit.listOutstanding(customerId).stream()
                .filter(r -> r.id().equals(receivableId) && (r.status() == EReceivableStatus.OUTSTANDING
                        || r.status() == EReceivableStatus.PARTIALLY_SETTLED))
                .findFirst()
                .orElseThrow(() -> new rw.afriteck.pms.common.exception.ResourceNotFoundException("Receivable", receivableId));
    }

    // ------------------------------------------------------------------ customer picker (typeahead)

    /** The &lt;option&gt; list of the customer picker: the first matches, narrowed by what the user types. */
    @GetMapping("/customers/options")
    @PreAuthorize(PICKER_ACCESS)
    String options(@RequestParam(required = false) String q, Model model) {
        List<CustomerOption> options = customers.search(q, PageRequest.of(0, PICKER_SIZE)).getContent().stream()
                .map(CreditCustomerController::option).toList();
        model.addAttribute("options", options);
        return "credit/fragments :: options";
    }

    private static CustomerOption option(CreditCustomerResponse c) {
        boolean usable = c.creditAllowed() && c.availableCredit().signum() > 0;
        String label = c.fullName() + " - " + c.phoneNumber() + " - " + money(c.availableCredit());
        return new CustomerOption(c.id(), usable ? label : label + " (no credit)", usable, c.availableCredit());
    }

    private static String money(BigDecimal v) {
        return String.format(java.util.Locale.ROOT, "%,.2f", v);
    }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}

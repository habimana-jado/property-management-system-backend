package rw.afriteck.pms.web.expense;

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
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.expense.dtos.CreateVendorRequest;
import rw.afriteck.pms.expense.dtos.VendorResponse;
import rw.afriteck.pms.expense.security.ExpensePermissions;
import rw.afriteck.pms.expense.service.VendorService;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.PageView;
import rw.afriteck.pms.web.support.UiUser;

import java.util.UUID;

/** Vendors (suppliers): list with inactive ones, create, edit, activate / deactivate, and the typeahead for bills. */
@Controller
@RequestMapping("/expense/vendors")
@RequiredArgsConstructor
class VendorWebController {

    private static final int PAGE_SIZE = 20;
    private static final String PICKER_ACCESS = "hasAnyAuthority('" + ExpensePermissions.Code.VENDOR_VIEW + "','"
            + ExpensePermissions.Code.VENDOR_MANAGE + "','" + ExpensePermissions.Code.BILL_RECORD + "','"
            + ExpensePermissions.Code.BILL_VIEW + "')";
    private static final String LIST_ACCESS = "hasAnyAuthority('" + ExpensePermissions.Code.VENDOR_VIEW + "','"
            + ExpensePermissions.Code.VENDOR_MANAGE + "')";

    private final VendorService vendors;
    private final UiUser uiUser;

    @GetMapping
    @PreAuthorize(LIST_ACCESS)
    String list(@RequestParam(required = false) String q, @RequestParam(required = false) String status,
                @RequestParam(defaultValue = "0") int page, Model model) {
        ERecordStatus wanted = "ACTIVE".equals(status) ? ERecordStatus.ACTIVE
                : "INACTIVE".equals(status) ? ERecordStatus.INACTIVE : null;
        var result = vendors.page(q, wanted, PageRequest.of(Math.max(0, page), PAGE_SIZE, Sort.by("name")));
        model.addAttribute("page", PageView.of(result, v -> v));
        model.addAttribute("q", q);
        model.addAttribute("status", status);
        model.addAttribute("canManage", uiUser.has(ExpensePermissions.Code.VENDOR_MANAGE));
        model.addAttribute("canRecord", uiUser.has(ExpensePermissions.Code.BILL_RECORD));
        model.addAttribute("canSeeBills", uiUser.has(ExpensePermissions.Code.BILL_VIEW));
        return "expense/vendors";
    }

    @GetMapping("/new")
    @PreAuthorize(ExpensePermissions.Has.VENDOR_MANAGE)
    String newForm(Model model) {
        model.addAttribute("form", new VendorForm());
        model.addAttribute("editing", null);
        return "expense/vendor-form";
    }

    @PostMapping
    @PreAuthorize(ExpensePermissions.Has.VENDOR_MANAGE)
    String create(@Valid @ModelAttribute("form") VendorForm form, BindingResult result, Model model, RedirectAttributes ra) {
        if (!result.hasErrors()) {
            try {
                VendorResponse created = vendors.create(toRequest(form));
                ra.addFlashAttribute("flash", Flash.success("expense.vendor.created", created.name()));
                return "redirect:/expense/vendors";
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        model.addAttribute("editing", null);
        return "expense/vendor-form";
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize(ExpensePermissions.Has.VENDOR_MANAGE)
    String editForm(@PathVariable UUID id, Model model) {
        VendorResponse v = vendors.get(id);
        VendorForm form = new VendorForm();
        form.setName(v.name());
        form.setPhone(v.phone());
        form.setEmail(v.email());
        form.setTinNumber(v.tinNumber());
        form.setAddress(v.address());
        form.setNotes(v.notes());
        model.addAttribute("form", form);
        model.addAttribute("editing", v);
        return "expense/vendor-form";
    }

    @PostMapping("/{id}")
    @PreAuthorize(ExpensePermissions.Has.VENDOR_MANAGE)
    String update(@PathVariable UUID id, @Valid @ModelAttribute("form") VendorForm form, BindingResult result,
                  Model model, RedirectAttributes ra) {
        VendorResponse current = vendors.get(id);
        if (!result.hasErrors()) {
            try {
                vendors.update(id, toRequest(form));
                ra.addFlashAttribute("flash", Flash.success("common.saved"));
                return "redirect:/expense/vendors";
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        model.addAttribute("editing", current);
        return "expense/vendor-form";
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize(ExpensePermissions.Has.VENDOR_MANAGE)
    String activate(@PathVariable UUID id, Model model) {
        return row(vendors.activate(id), model);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize(ExpensePermissions.Has.VENDOR_MANAGE)
    String deactivate(@PathVariable UUID id, Model model) {
        return row(vendors.deactivate(id), model);
    }

    /** {@code <option>} list for the vendor pickers (typeahead, at most 20 active vendors). */
    @GetMapping("/options")
    @PreAuthorize(PICKER_ACCESS)
    String options(@RequestParam(required = false) String q, @RequestParam(required = false) UUID selected, Model model) {
        model.addAttribute("options", vendors.search(q));
        model.addAttribute("selected", selected);
        return "expense/fragments :: vendorOptions";
    }

    private String row(VendorResponse v, Model model) {
        model.addAttribute("v", v);
        model.addAttribute("canManage", true);
        model.addAttribute("canRecord", uiUser.has(ExpensePermissions.Code.BILL_RECORD));
        model.addAttribute("canSeeBills", uiUser.has(ExpensePermissions.Code.BILL_VIEW));
        return "expense/vendors :: row";
    }

    private static CreateVendorRequest toRequest(VendorForm f) {
        return new CreateVendorRequest(f.getName(), f.getPhone(), f.getEmail(), f.getTinNumber(), f.getAddress(), f.getNotes());
    }
}

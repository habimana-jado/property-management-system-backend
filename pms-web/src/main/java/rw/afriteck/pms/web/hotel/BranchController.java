package rw.afriteck.pms.web.hotel;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.common.exception.ForbiddenException;
import rw.afriteck.pms.common.security.BranchAccessGuard;
import rw.afriteck.pms.property.dtos.CreateHotelBranchRequest;
import rw.afriteck.pms.property.dtos.HotelBranchResponse;
import rw.afriteck.pms.property.security.HotelPermissions;
import rw.afriteck.pms.property.service.HotelBranchService;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.UiUser;

import java.util.List;
import java.util.UUID;

/**
 * Branches of the hotel. The branch service has no branch check of its own, and a branch is a hotel-level thing,
 * so a branch-bound account may see its own branch but never create or change branches.
 */
@Controller
@RequestMapping("/hotel/branches")
@RequiredArgsConstructor
class BranchController {

    private final HotelBranchService branches;
    private final BranchAccessGuard guard;
    private final UiUser uiUser;

    @GetMapping
    @PreAuthorize(HotelPermissions.Has.BRANCH_VIEW)
    String list(Model model) {
        List<HotelBranchResponse> all = branches.findAll(PageRequest.of(0, 100, Sort.by("name"))).getContent();
        var locked = guard.restrictedBranchId();
        if (locked.isPresent()) {
            all = all.stream().filter(b -> b.id().equals(locked.get())).toList();
        }
        model.addAttribute("branches", all);
        model.addAttribute("canManage", canManage());
        return "hotel/branches";
    }

    @GetMapping("/new")
    @PreAuthorize(HotelPermissions.Has.BRANCH_MANAGE)
    String newForm(Model model) {
        requireHotelWide();
        model.addAttribute("form", new BranchForm());
        model.addAttribute("editing", false);
        return "hotel/branch-form";
    }

    @PostMapping
    @PreAuthorize(HotelPermissions.Has.BRANCH_MANAGE)
    String create(@Valid @ModelAttribute("form") BranchForm form, BindingResult result,
                  Model model, RedirectAttributes redirect) {
        requireHotelWide();
        checkDuplicateName(form, null, result);
        if (!result.hasErrors()) {
            try {
                branches.create(request(form));
                redirect.addFlashAttribute("flash", Flash.success("setup.branch.created", form.getName()));
                return "redirect:/hotel/branches";
            } catch (DataIntegrityViolationException e) {
                result.rejectValue("name", "setup.duplicate.name", "This name is already used");
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        model.addAttribute("editing", false);
        return "hotel/branch-form";
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize(HotelPermissions.Has.BRANCH_MANAGE)
    String editForm(@PathVariable UUID id, Model model) {
        requireHotelWide();
        HotelBranchResponse b = branches.findOne(id);
        BranchForm form = new BranchForm();
        form.setName(b.name());
        form.setLocation(b.location());
        form.setContactNumber1(b.contactNumber1());
        form.setContactNumber2(b.contactNumber2());
        model.addAttribute("form", form);
        model.addAttribute("branch", b);
        model.addAttribute("editing", true);
        return "hotel/branch-form";
    }

    @PostMapping("/{id}")
    @PreAuthorize(HotelPermissions.Has.BRANCH_MANAGE)
    String update(@PathVariable UUID id, @Valid @ModelAttribute("form") BranchForm form, BindingResult result,
                  Model model, RedirectAttributes redirect) {
        requireHotelWide();
        HotelBranchResponse current = branches.findOne(id);
        checkDuplicateName(form, id, result);
        if (!result.hasErrors()) {
            try {
                branches.update(id, request(form));
                redirect.addFlashAttribute("flash", Flash.success("common.saved"));
                return "redirect:/hotel/branches";
            } catch (DataIntegrityViolationException e) {
                result.rejectValue("name", "setup.duplicate.name", "This name is already used");
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        model.addAttribute("branch", current);
        model.addAttribute("editing", true);
        return "hotel/branch-form";
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize(HotelPermissions.Has.BRANCH_MANAGE)
    String activate(@PathVariable UUID id, Model model) {
        requireHotelWide();
        return row(branches.activate(id), model);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize(HotelPermissions.Has.BRANCH_MANAGE)
    String deactivate(@PathVariable UUID id, Model model) {
        requireHotelWide();
        return row(branches.deactivate(id), model);
    }

    private String row(HotelBranchResponse b, Model model) {
        model.addAttribute("b", b);
        model.addAttribute("canManage", true);
        return "hotel/branches :: row";
    }

    private void checkDuplicateName(BranchForm form, UUID selfId, BindingResult result) {
        if (form.getName() == null) return;
        boolean taken = branches.findAll(PageRequest.of(0, 100)).getContent().stream()
                .anyMatch(b -> !b.id().equals(selfId) && b.name().equalsIgnoreCase(form.getName()));
        if (taken) {
            result.rejectValue("name", "setup.duplicate.name", "This name is already used");
        }
    }

    private static CreateHotelBranchRequest request(BranchForm f) {
        return new CreateHotelBranchRequest(f.getName(), f.getLocation(), blankToNull(f.getContactNumber1()),
                blankToNull(f.getContactNumber2()));
    }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }

    private boolean canManage() {
        return guard.restrictedBranchId().isEmpty() && uiUser.has(HotelPermissions.Code.BRANCH_MANAGE);
    }

    private void requireHotelWide() {
        if (guard.restrictedBranchId().isPresent()) {
            throw new ForbiddenException("BRANCH_SCOPE", "Only a hotel-wide account can manage branches");
        }
    }
}

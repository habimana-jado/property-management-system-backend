package rw.afriteck.pms.web.pos;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.pos.dtos.CreatePOSProductCategoryRequest;
import rw.afriteck.pms.pos.dtos.CreateTerminalRequest;
import rw.afriteck.pms.pos.dtos.POSProductCategoryResponse;
import rw.afriteck.pms.pos.dtos.POSTerminalResponse;
import rw.afriteck.pms.pos.dtos.UpdatePOSProductCategoryRequest;
import rw.afriteck.pms.pos.security.PosPermissions;
import rw.afriteck.pms.pos.service.POSProductCategoryService;
import rw.afriteck.pms.pos.service.POSTerminalService;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.UiUser;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Setup of the POS: terminals (tills) and product categories. Both are small lists, so terminals are created from a
 * form on the list page and categories use a small form page. Rows show inactive entries with activate / deactivate.
 * The branch always comes from {@link PosScope}; a branch id in a request must match it.
 */
@Controller
@RequestMapping(PosSetupController.BASE)
@RequiredArgsConstructor
class PosSetupController {

    static final String BASE = "/admin/setup/pos";

    private final PosScope scope;
    private final POSTerminalService terminals;
    private final POSProductCategoryService categories;
    private final UiUser uiUser;

    // ------------------------------------------------------------------ terminals

    @GetMapping("/terminals")
    @PreAuthorize(PosAccess.TERMINAL_ANY)
    String terminalList(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId, Model model) {
        PosScope.Scope s = scope.resolve(me, branchId);
        terminalModel(model, s, new PosTerminalForm());
        return "pos/setup/terminals";
    }

    @PostMapping("/terminals")
    @PreAuthorize(PosPermissions.Has.TERMINAL_MANAGE)
    String terminalCreate(@AuthenticationPrincipal StaffPrincipal me, @RequestParam UUID branchId,
                          @Valid @ModelAttribute("form") PosTerminalForm form, BindingResult result,
                          Model model, RedirectAttributes redirect) {
        PosScope.Scope s = scope.resolve(me, branchId);
        PosScope.requireBranch(s, branchId);
        if (!result.hasErrors()) {
            try {
                terminals.create(new CreateTerminalRequest(branchId, form.getCode(), form.getName()));
                redirect.addFlashAttribute("flash", Flash.success("pos.terminal.created", form.getCode()));
                return redirect("/terminals", branchId);
            } catch (DataIntegrityViolationException | BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        terminalModel(model, s, form);
        return "pos/setup/terminals";
    }

    @PostMapping("/terminals/{id}/activate")
    @PreAuthorize(PosPermissions.Has.TERMINAL_MANAGE)
    String terminalActivate(@PathVariable UUID id, Model model) {
        return terminalRow(terminals.activate(id), model);
    }

    @PostMapping("/terminals/{id}/deactivate")
    @PreAuthorize(PosPermissions.Has.TERMINAL_MANAGE)
    String terminalDeactivate(@PathVariable UUID id, Model model) {
        return terminalRow(terminals.deactivate(id), model);
    }

    private String terminalRow(POSTerminalResponse t, Model model) {
        model.addAttribute("t", t);
        model.addAttribute("canManage", true);
        return "pos/setup/terminals :: row";
    }

    private void terminalModel(Model model, PosScope.Scope s, PosTerminalForm form) {
        model.addAttribute("scope", s);
        model.addAttribute("form", form);
        model.addAttribute("canManage", uiUser.has(PosPermissions.Code.TERMINAL_MANAGE));
        model.addAttribute("terminals", s.branch() == null ? List.of() : terminals.findByHotelBranch(s.branchId()).stream()
                .sorted(Comparator.comparing(POSTerminalResponse::code, String.CASE_INSENSITIVE_ORDER)).toList());
    }

    // ------------------------------------------------------------------ categories

    @GetMapping("/categories")
    @PreAuthorize(PosAccess.CATALOG_ANY)
    String categoryList(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId, Model model) {
        PosScope.Scope s = scope.resolve(me, branchId);
        model.addAttribute("scope", s);
        model.addAttribute("canManage", uiUser.has(PosPermissions.Code.CATALOG_MANAGE));
        model.addAttribute("categories", s.branch() == null ? List.of() : categoriesOf(s.branchId()));
        return "pos/setup/categories";
    }

    @GetMapping("/categories/new")
    @PreAuthorize(PosPermissions.Has.CATALOG_MANAGE)
    String categoryNew(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                       Model model, RedirectAttributes redirect) {
        PosScope.Scope s = scope.resolve(me, branchId);
        if (s.branch() == null) {
            redirect.addFlashAttribute("flash", Flash.error("pos.setup.pickBranch"));
            return redirect("/categories", null);
        }
        categoryForm(model, s, new PosCategoryForm(), null);
        return "pos/setup/category-form";
    }

    @PostMapping("/categories")
    @PreAuthorize(PosPermissions.Has.CATALOG_MANAGE)
    String categoryCreate(@AuthenticationPrincipal StaffPrincipal me, @RequestParam UUID branchId,
                          @Valid @ModelAttribute("form") PosCategoryForm form, BindingResult result,
                          Model model, RedirectAttributes redirect) {
        PosScope.Scope s = scope.resolve(me, branchId);
        PosScope.requireBranch(s, branchId);
        if (!result.hasErrors()) {
            try {
                categories.create(new CreatePOSProductCategoryRequest(branchId, form.getCategoryName()));
                redirect.addFlashAttribute("flash", Flash.success("pos.category.created", form.getCategoryName()));
                return redirect("/categories", branchId);
            } catch (DataIntegrityViolationException | BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        categoryForm(model, s, form, null);
        return "pos/setup/category-form";
    }

    @GetMapping("/categories/{id}/edit")
    @PreAuthorize(PosPermissions.Has.CATALOG_MANAGE)
    String categoryEdit(@AuthenticationPrincipal StaffPrincipal me, @PathVariable UUID id, Model model) {
        POSProductCategoryResponse c = categories.findById(id);                // branch-checked
        PosCategoryForm form = new PosCategoryForm();
        form.setCategoryName(c.categoryName());
        categoryForm(model, scope.resolve(me, c.hotelBranchId()), form, c);
        return "pos/setup/category-form";
    }

    @PostMapping("/categories/{id}")
    @PreAuthorize(PosPermissions.Has.CATALOG_MANAGE)
    String categoryUpdate(@AuthenticationPrincipal StaffPrincipal me, @PathVariable UUID id,
                          @Valid @ModelAttribute("form") PosCategoryForm form, BindingResult result,
                          Model model, RedirectAttributes redirect) {
        POSProductCategoryResponse c = categories.findById(id);
        if (!result.hasErrors()) {
            try {
                categories.update(id, new UpdatePOSProductCategoryRequest(form.getCategoryName()));
                redirect.addFlashAttribute("flash", Flash.success("common.saved"));
                return redirect("/categories", c.hotelBranchId());
            } catch (DataIntegrityViolationException | BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        categoryForm(model, scope.resolve(me, c.hotelBranchId()), form, c);
        return "pos/setup/category-form";
    }

    @PostMapping("/categories/{id}/activate")
    @PreAuthorize(PosPermissions.Has.CATALOG_MANAGE)
    String categoryActivate(@PathVariable UUID id, Model model) {
        return categoryRow(categories.activate(id), model);
    }

    @PostMapping("/categories/{id}/deactivate")
    @PreAuthorize(PosPermissions.Has.CATALOG_MANAGE)
    String categoryDeactivate(@PathVariable UUID id, Model model) {
        return categoryRow(categories.deactivate(id), model);
    }

    private String categoryRow(POSProductCategoryResponse c, Model model) {
        model.addAttribute("c", c);
        model.addAttribute("canManage", true);
        return "pos/setup/categories :: row";
    }

    private void categoryForm(Model model, PosScope.Scope s, PosCategoryForm form, POSProductCategoryResponse editing) {
        model.addAttribute("scope", s);
        model.addAttribute("form", form);
        model.addAttribute("editing", editing);
    }

    private List<POSProductCategoryResponse> categoriesOf(UUID branchId) {
        return categories.findByHotelBranch(branchId).stream()
                .sorted(Comparator.comparing(POSProductCategoryResponse::categoryName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    static String redirect(String page, UUID branchId) {
        return "redirect:" + UriComponentsBuilder.fromPath(BASE + page)
                .queryParamIfPresent("branchId", java.util.Optional.ofNullable(branchId))
                .build().toUriString();
    }

}

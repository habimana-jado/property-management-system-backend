package rw.afriteck.pms.web.expense;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.expense.dtos.ExpenseCategoryRequest;
import rw.afriteck.pms.expense.dtos.ExpenseCategoryResponse;
import rw.afriteck.pms.expense.enums.EExpenseKind;
import rw.afriteck.pms.expense.security.ExpensePermissions;
import rw.afriteck.pms.expense.service.ExpenseCategoryService;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.UiUser;

import java.util.UUID;

/**
 * Expense categories. Each is either COST OF GOODS (what it costs to get stock in) or OPERATING (everything else);
 * the profit report relies on that split. A category in use is deactivated, never deleted. The hotel gets a default
 * set the first time the list is opened.
 */
@Controller
@RequestMapping("/expense/categories")
@RequiredArgsConstructor
class CategoryWebController {

    private static final String LIST_ACCESS = "hasAnyAuthority('" + ExpensePermissions.Code.BILL_VIEW + "','"
            + ExpensePermissions.Code.CATEGORY_MANAGE + "')";

    private final ExpenseCategoryService categories;
    private final UiUser uiUser;

    @GetMapping
    @PreAuthorize(LIST_ACCESS)
    String list(Model model) {
        listModel(model, new CategoryForm());
        return "expense/categories";
    }

    @PostMapping
    @PreAuthorize(ExpensePermissions.Has.CATEGORY_MANAGE)
    String create(@Valid @ModelAttribute("form") CategoryForm form, BindingResult result, Model model, RedirectAttributes ra) {
        if (!result.hasErrors()) {
            try {
                categories.create(new ExpenseCategoryRequest(form.getName(), form.getKind()));
                ra.addFlashAttribute("flash", Flash.success("expense.category.created", form.getName()));
                return "redirect:/expense/categories";
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        listModel(model, form);
        return "expense/categories";
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize(ExpensePermissions.Has.CATEGORY_MANAGE)
    String editForm(@PathVariable UUID id, Model model) {
        ExpenseCategoryResponse c = find(id);
        CategoryForm form = new CategoryForm();
        form.setName(c.name());
        form.setKind(c.kind());
        model.addAttribute("form", form);
        model.addAttribute("editing", c);
        model.addAttribute("kinds", EExpenseKind.values());
        return "expense/category-form";
    }

    @PostMapping("/{id}")
    @PreAuthorize(ExpensePermissions.Has.CATEGORY_MANAGE)
    String update(@PathVariable UUID id, @Valid @ModelAttribute("form") CategoryForm form, BindingResult result,
                  Model model, RedirectAttributes ra) {
        ExpenseCategoryResponse current = find(id);
        if (!result.hasErrors()) {
            try {
                categories.update(id, new ExpenseCategoryRequest(form.getName(), form.getKind()));
                ra.addFlashAttribute("flash", Flash.success("common.saved"));
                return "redirect:/expense/categories";
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        model.addAttribute("editing", current);
        model.addAttribute("kinds", EExpenseKind.values());
        return "expense/category-form";
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize(ExpensePermissions.Has.CATEGORY_MANAGE)
    String activate(@PathVariable UUID id, Model model) {
        return row(categories.activate(id), model);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize(ExpensePermissions.Has.CATEGORY_MANAGE)
    String deactivate(@PathVariable UUID id, Model model) {
        return row(categories.deactivate(id), model);
    }

    private String row(ExpenseCategoryResponse c, Model model) {
        model.addAttribute("c", c);
        model.addAttribute("canManage", true);
        return "expense/categories :: row";
    }

    private void listModel(Model model, CategoryForm form) {
        model.addAttribute("form", form);
        model.addAttribute("categories", categories.list(false));
        model.addAttribute("kinds", EExpenseKind.values());
        model.addAttribute("canManage", uiUser.has(ExpensePermissions.Code.CATEGORY_MANAGE));
    }

    private ExpenseCategoryResponse find(UUID id) {
        return categories.list(false).stream().filter(c -> c.id().equals(id)).findFirst()
                .orElseThrow(() -> new rw.afriteck.pms.common.exception.ResourceNotFoundException("Expense category", id));
    }
}

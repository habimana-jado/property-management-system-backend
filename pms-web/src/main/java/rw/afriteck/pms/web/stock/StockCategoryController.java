package rw.afriteck.pms.web.stock;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.common.exception.StockNotFoundException;
import rw.afriteck.pms.stock.api.CatalogSetupApi;
import rw.afriteck.pms.stock.api.setup.CategoryCommand;
import rw.afriteck.pms.stock.api.setup.CategoryUpdateCommand;
import rw.afriteck.pms.stock.api.setup.CategoryView;
import rw.afriteck.pms.stock.web.security.StockPermissions;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.UiUser;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** Stock categories (hotel-wide catalog). The service checks code uniqueness and parent cycles. */
@Controller
@RequestMapping("/stock/categories")
@RequiredArgsConstructor
class StockCategoryController {

    private final CatalogSetupApi catalog;
    private final UiUser uiUser;

    @GetMapping
    @PreAuthorize(StockPermissions.Has.CATALOG_VIEW)
    String list(Model model) {
        List<CategoryView> all = catalog.categories(true);
        model.addAttribute("categories", all);
        model.addAttribute("names", all.stream().collect(Collectors.toMap(CategoryView::id, CategoryView::name)));
        model.addAttribute("canManage", uiUser.has(StockPermissions.Code.CATALOG_MANAGE));
        return "stock/categories";
    }

    @GetMapping("/new")
    @PreAuthorize(StockPermissions.Has.CATALOG_MANAGE)
    String newForm(Model model) {
        formModel(model, new StockCategoryForm(), null);
        return "stock/category-form";
    }

    @PostMapping
    @PreAuthorize(StockPermissions.Has.CATALOG_MANAGE)
    String create(@Valid @ModelAttribute("form") StockCategoryForm form, BindingResult result,
                  Model model, RedirectAttributes redirect) {
        if (form.getCode() == null || form.getCode().isBlank()) result.rejectValue("code", "stock.code.required", "Enter a code");
        if (!result.hasErrors()) {
            try {
                catalog.createCategory(new CategoryCommand(form.getCode(), form.getName(), form.getParentId()));
                redirect.addFlashAttribute("flash", Flash.success("stock.category.created", form.getName()));
                return "redirect:/stock/categories";
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        formModel(model, form, null);
        return "stock/category-form";
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize(StockPermissions.Has.CATALOG_MANAGE)
    String editForm(@PathVariable UUID id, Model model) {
        CategoryView c = find(id);
        StockCategoryForm form = new StockCategoryForm();
        form.setCode(c.code());
        form.setName(c.name());
        form.setParentId(c.parentId());
        formModel(model, form, c);
        return "stock/category-form";
    }

    @PostMapping("/{id}")
    @PreAuthorize(StockPermissions.Has.CATALOG_MANAGE)
    String update(@PathVariable UUID id, @Valid @ModelAttribute("form") StockCategoryForm form, BindingResult result,
                  Model model, RedirectAttributes redirect) {
        CategoryView c = find(id);
        if (!result.hasErrors()) {
            try {
                catalog.updateCategory(id, new CategoryUpdateCommand(form.getName(), form.getParentId()));
                redirect.addFlashAttribute("flash", Flash.success("common.saved"));
                return "redirect:/stock/categories";
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        form.setCode(c.code());
        formModel(model, form, c);
        return "stock/category-form";
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize(StockPermissions.Has.CATALOG_MANAGE)
    String activate(@PathVariable UUID id, Model model) {
        catalog.setCategoryActive(id, true);
        return row(id, model);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize(StockPermissions.Has.CATALOG_MANAGE)
    String deactivate(@PathVariable UUID id, Model model) {
        catalog.setCategoryActive(id, false);
        return row(id, model);
    }

    private String row(UUID id, Model model) {
        List<CategoryView> all = catalog.categories(true);
        model.addAttribute("c", all.stream().filter(x -> x.id().equals(id)).findFirst()
                .orElseThrow(() -> new StockNotFoundException("Category not found")));
        model.addAttribute("names", all.stream().collect(Collectors.toMap(CategoryView::id, CategoryView::name)));
        model.addAttribute("canManage", true);
        return "stock/categories :: row";
    }

    private CategoryView find(UUID id) {
        return catalog.categories(true).stream().filter(c -> c.id().equals(id)).findFirst()
                .orElseThrow(() -> new StockNotFoundException("Category not found"));
    }

    private void formModel(Model model, StockCategoryForm form, CategoryView editing) {
        model.addAttribute("form", form);
        model.addAttribute("category", editing);
        model.addAttribute("editing", editing != null);
        model.addAttribute("parents", catalog.categories(false).stream()
                .filter(p -> editing == null || !p.id().equals(editing.id())).toList());
    }
}

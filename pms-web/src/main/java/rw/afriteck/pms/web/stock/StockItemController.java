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
import rw.afriteck.pms.stock.api.CatalogSetupApi;
import rw.afriteck.pms.stock.api.enums.EItemType;
import rw.afriteck.pms.stock.api.query.ItemSearch;
import rw.afriteck.pms.stock.api.setup.ItemCommand;
import rw.afriteck.pms.stock.api.setup.ItemUpdateCommand;
import rw.afriteck.pms.stock.api.setup.ItemView;
import rw.afriteck.pms.stock.api.setup.PackagingCommand;
import rw.afriteck.pms.stock.web.security.StockPermissions;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.UiUser;

import java.util.UUID;

/** Stock items (hotel-wide catalog) and their packaging. Base-unit and uniqueness rules live in the service. */
@Controller
@RequestMapping("/stock/items")
@RequiredArgsConstructor
class StockItemController {

    private static final int PAGE_SIZE = 20;

    private final CatalogSetupApi catalog;
    private final UiUser uiUser;

    @GetMapping
    @PreAuthorize(StockPermissions.Has.CATALOG_VIEW)
    String list(@RequestParam(required = false) String q, @RequestParam(required = false) UUID categoryId,
                @RequestParam(required = false) EItemType type, @RequestParam(defaultValue = "false") boolean showInactive,
                @RequestParam(defaultValue = "0") int page, Model model) {
        var result = catalog.searchItems(new ItemSearch(q, categoryId, type, !showInactive), page, PAGE_SIZE);
        model.addAttribute("page", StockPaging.view(result, i -> i));
        model.addAttribute("q", q);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("type", type);
        model.addAttribute("showInactive", showInactive);
        model.addAttribute("categories", catalog.categories(false));
        model.addAttribute("types", EItemType.values());
        model.addAttribute("canManage", uiUser.has(StockPermissions.Code.CATALOG_MANAGE));
        return "stock/items";
    }

    @GetMapping("/new")
    @PreAuthorize(StockPermissions.Has.CATALOG_MANAGE)
    String newForm(Model model) {
        formModel(model, new StockItemForm(), null);
        return "stock/item-form";
    }

    @PostMapping
    @PreAuthorize(StockPermissions.Has.CATALOG_MANAGE)
    String create(@Valid @ModelAttribute("form") StockItemForm form, BindingResult result,
                  Model model, RedirectAttributes redirect) {
        if (form.getCode() == null || form.getCode().isBlank()) result.rejectValue("code", "stock.code.required", "Enter a code");
        if (!result.hasErrors()) {
            try {
                ItemView created = catalog.createItem(new ItemCommand(form.getCode(), form.getName(), blankToNull(form.getDescription()),
                        form.getCategoryId(), form.getBaseUnitId(), form.getItemType(), form.getReorderLevel()));
                redirect.addFlashAttribute("flash", Flash.success("stock.item.created", created.name()));
                return "redirect:/stock/items/" + created.id() + "/edit";   // packaging is added next
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        formModel(model, form, null);
        return "stock/item-form";
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize(StockPermissions.Has.CATALOG_VIEW)
    String editForm(@PathVariable UUID id, Model model) {
        ItemView i = catalog.item(id);
        StockItemForm form = new StockItemForm();
        form.setCode(i.code());
        form.setName(i.name());
        form.setDescription(i.description());
        form.setCategoryId(i.categoryId());
        form.setBaseUnitId(i.baseUnitId());
        form.setItemType(i.itemType());
        form.setReorderLevel(i.reorderLevel());
        formModel(model, form, i);
        return "stock/item-form";
    }

    @PostMapping("/{id}")
    @PreAuthorize(StockPermissions.Has.CATALOG_MANAGE)
    String update(@PathVariable UUID id, @Valid @ModelAttribute("form") StockItemForm form, BindingResult result,
                  Model model, RedirectAttributes redirect) {
        ItemView current = catalog.item(id);
        if (!result.hasErrors()) {
            try {
                catalog.updateItem(id, new ItemUpdateCommand(form.getName(), blankToNull(form.getDescription()),
                        form.getCategoryId(), form.getBaseUnitId(), form.getItemType(), form.getReorderLevel()));
                redirect.addFlashAttribute("flash", Flash.success("common.saved"));
                return "redirect:/stock/items/" + id + "/edit";
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        form.setCode(current.code());
        formModel(model, form, current);
        return "stock/item-form";
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize(StockPermissions.Has.CATALOG_MANAGE)
    String activate(@PathVariable UUID id, Model model) {
        catalog.setItemActive(id, true);
        return row(id, model);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize(StockPermissions.Has.CATALOG_MANAGE)
    String deactivate(@PathVariable UUID id, Model model) {
        catalog.setItemActive(id, false);
        return row(id, model);
    }

    // ---- packaging ----
    @PostMapping("/{id}/packagings")
    @PreAuthorize(StockPermissions.Has.CATALOG_MANAGE)
    String putPackaging(@PathVariable UUID id, @Valid @ModelAttribute("packagingForm") PackagingForm pf, BindingResult result,
                        Model model, RedirectAttributes redirect) {
        if (!result.hasErrors()) {
            try {
                catalog.putPackaging(id, new PackagingCommand(pf.getUnitId(), pf.getQuantityInBaseUnit()));
                redirect.addFlashAttribute("flash", Flash.success("stock.packaging.saved"));
                return "redirect:/stock/items/" + id + "/edit";
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        ItemView i = catalog.item(id);
        StockItemForm form = new StockItemForm();
        form.setCode(i.code());
        form.setName(i.name());
        form.setDescription(i.description());
        form.setCategoryId(i.categoryId());
        form.setBaseUnitId(i.baseUnitId());
        form.setItemType(i.itemType());
        form.setReorderLevel(i.reorderLevel());
        model.addAttribute("form", form);
        formModel(model, form, i);
        model.addAttribute("packagingForm", pf);                        // keep the typed values and the errors
        return "stock/item-form";
    }

    @PostMapping("/{id}/packagings/{unitId}/remove")
    @PreAuthorize(StockPermissions.Has.CATALOG_MANAGE)
    String removePackaging(@PathVariable UUID id, @PathVariable UUID unitId, RedirectAttributes redirect) {
        try {
            catalog.removePackaging(id, unitId);
            redirect.addFlashAttribute("flash", Flash.success("stock.packaging.removed"));
        } catch (BusinessException e) {
            redirect.addFlashAttribute("flash", Flash.errorText(e.getMessage()));
        }
        return "redirect:/stock/items/" + id + "/edit";
    }

    private String row(UUID id, Model model) {
        model.addAttribute("i", catalog.item(id));
        model.addAttribute("canManage", true);
        return "stock/items :: row";
    }

    private void formModel(Model model, StockItemForm form, ItemView editing) {
        model.addAttribute("form", form);
        model.addAttribute("item", editing);
        model.addAttribute("editing", editing != null);
        model.addAttribute("canManage", uiUser.has(StockPermissions.Code.CATALOG_MANAGE));
        model.addAttribute("categories", catalog.categories(false));
        var units = new java.util.ArrayList<>(catalog.units());
        if (editing != null && units.stream().noneMatch(u -> u.id().equals(editing.baseUnitId()))) {
            // an item keeps showing its base unit even after the unit was hidden
            catalog.unitsIncludingInactive().stream().filter(u -> u.id().equals(editing.baseUnitId())).findFirst().ifPresent(units::add);
        }
        model.addAttribute("units", units);
        model.addAttribute("types", EItemType.values());
        if (!model.containsAttribute("packagingForm")) model.addAttribute("packagingForm", new PackagingForm());
    }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}

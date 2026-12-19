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
import rw.afriteck.pms.stock.api.RecipeSetupApi;
import rw.afriteck.pms.stock.api.query.ItemSearch;
import rw.afriteck.pms.stock.api.setup.RecipeCommand;
import rw.afriteck.pms.stock.api.setup.RecipeLineCommand;
import rw.afriteck.pms.stock.api.setup.RecipeView;
import rw.afriteck.pms.stock.web.security.StockPermissions;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.UiUser;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Recipes (hotel-wide catalog): what a menu item consumes when it is sold. Linked to menu items on the menu item form. */
@Controller
@RequestMapping("/stock/recipes")
@RequiredArgsConstructor
class StockRecipeController {

    private static final int PAGE_SIZE = 20;
    private static final int ITEM_LIMIT = 500;

    private final RecipeSetupApi recipes;
    private final CatalogSetupApi catalog;
    private final UiUser uiUser;

    @GetMapping
    @PreAuthorize(StockPermissions.Has.CATALOG_VIEW)
    String list(@RequestParam(required = false) String q, @RequestParam(defaultValue = "false") boolean showInactive,
                @RequestParam(defaultValue = "0") int page, Model model) {
        var result = recipes.recipes(q == null || q.isBlank() ? null : q.trim(), !showInactive, page, PAGE_SIZE);
        model.addAttribute("page", StockPaging.view(result, r -> r));
        model.addAttribute("q", q);
        model.addAttribute("showInactive", showInactive);
        model.addAttribute("canManage", uiUser.has(StockPermissions.Code.RECIPE_MANAGE));
        return "stock/recipes";
    }

    @GetMapping("/new")
    @PreAuthorize(StockPermissions.Has.RECIPE_MANAGE)
    String newForm(Model model) {
        formModel(model, new RecipeForm(), null, List.of());
        return "stock/recipe-form";
    }

    @PostMapping
    @PreAuthorize(StockPermissions.Has.RECIPE_MANAGE)
    String create(@Valid @ModelAttribute("form") RecipeForm form, BindingResult result, Model model, RedirectAttributes redirect) {
        List<StockLineRow> rows = prepare(form, result);
        if (!result.hasErrors()) {
            try {
                RecipeView created = recipes.createRecipe(command(form));
                redirect.addFlashAttribute("flash", Flash.success("stock.recipe.created", created.name()));
                return "redirect:/stock/recipes";
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        formModel(model, form, null, rows);
        return "stock/recipe-form";
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize(StockPermissions.Has.CATALOG_VIEW)
    String editForm(@PathVariable UUID id, Model model) {
        RecipeView r = recipes.recipe(id);
        RecipeForm form = new RecipeForm();
        form.setName(r.name());
        List<StockLineRow> rows = r.lines().stream().map(l -> new StockLineRow(l.ingredientId(),
                l.ingredientCode() + " - " + l.ingredientName(), l.quantity(), l.unitId(), l.unitCode())).toList();
        rows.forEach(x -> { StockLineForm lf = new StockLineForm(); lf.setItemId(x.itemId()); lf.setQuantity(x.quantity()); lf.setUnitId(x.unitId()); form.getLines().add(lf); });
        formModel(model, form, r, rows);
        return "stock/recipe-form";
    }

    @PostMapping("/{id}")
    @PreAuthorize(StockPermissions.Has.RECIPE_MANAGE)
    String update(@PathVariable UUID id, @Valid @ModelAttribute("form") RecipeForm form, BindingResult result,
                  Model model, RedirectAttributes redirect) {
        RecipeView current = recipes.recipe(id);
        List<StockLineRow> rows = prepare(form, result);
        if (!result.hasErrors()) {
            try {
                recipes.updateRecipe(id, command(form));
                redirect.addFlashAttribute("flash", Flash.success("common.saved"));
                return "redirect:/stock/recipes";
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        formModel(model, form, current, rows);
        return "stock/recipe-form";
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize(StockPermissions.Has.RECIPE_MANAGE)
    String activate(@PathVariable UUID id, Model model) {
        recipes.setRecipeActive(id, true);
        return row(id, model);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize(StockPermissions.Has.RECIPE_MANAGE)
    String deactivate(@PathVariable UUID id, Model model) {
        recipes.setRecipeActive(id, false);
        return row(id, model);
    }

    private String row(UUID id, Model model) {
        model.addAttribute("r", recipes.recipe(id));
        model.addAttribute("canManage", true);
        return "stock/recipes :: row";
    }

    /** Drops blank rows, checks the lines and returns them as rows to show again if the post fails. */
    private List<StockLineRow> prepare(RecipeForm form, BindingResult result) {
        form.getLines().removeIf(l -> l == null || (l.getItemId() == null && l.getQuantity() == null));
        if (form.getLines().isEmpty()) {
            result.reject("stock.recipe.noLines", "Add at least one ingredient");
        }
        for (StockLineForm l : form.getLines()) {
            if (l.getItemId() == null || l.getUnitId() == null || l.getQuantity() == null || l.getQuantity().signum() <= 0) {
                result.reject("stock.doc.badLine", "Every line needs an item, a unit and a quantity above zero");
                break;
            }
        }
        List<ItemOption> items = ItemOption.all(catalog.searchItems(new ItemSearch(null, null, null, true), 0, ITEM_LIMIT).items());
        List<StockLineRow> rows = new ArrayList<>();
        for (StockLineForm l : form.getLines()) {
            items.stream().filter(i -> i.id().equals(l.getItemId())).findFirst().ifPresent(o ->
                    rows.add(new StockLineRow(o.id(), o.label(), l.getQuantity(), l.getUnitId(), o.unitCode(l.getUnitId()))));
        }
        return rows;
    }

    private static RecipeCommand command(RecipeForm form) {
        return new RecipeCommand(form.getName(), form.getLines().stream()
                .map(l -> new RecipeLineCommand(l.getItemId(), l.getQuantity(), l.getUnitId())).toList());
    }

    private void formModel(Model model, RecipeForm form, RecipeView editing, List<StockLineRow> rows) {
        model.addAttribute("form", form);
        model.addAttribute("recipe", editing);
        model.addAttribute("editing", editing != null);
        model.addAttribute("canManage", uiUser.has(StockPermissions.Code.RECIPE_MANAGE));
        model.addAttribute("items", ItemOption.all(catalog.searchItems(new ItemSearch(null, null, null, true), 0, ITEM_LIMIT).items()));
        model.addAttribute("rows", rows);
    }
}

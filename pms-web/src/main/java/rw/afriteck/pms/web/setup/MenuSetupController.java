package rw.afriteck.pms.web.setup;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.restaurant.dtos.CreateMenuMasterRequest;
import rw.afriteck.pms.restaurant.dtos.MenuCategoryResponse;
import rw.afriteck.pms.restaurant.dtos.MenuMasterResponse;
import rw.afriteck.pms.restaurant.dtos.RestaurantResponse;
import rw.afriteck.pms.restaurant.enums.EMenuItemType;
import rw.afriteck.pms.restaurant.enums.EPackageType;
import rw.afriteck.pms.restaurant.security.RestaurantPermissions;
import rw.afriteck.pms.restaurant.service.MenuCategoryService;
import rw.afriteck.pms.restaurant.service.MenuMasterService;
import rw.afriteck.pms.restaurant.service.RestaurantService;
import rw.afriteck.pms.stock.api.CatalogSetupApi;
import rw.afriteck.pms.stock.api.RecipeSetupApi;
import rw.afriteck.pms.stock.api.query.ItemSearch;
import rw.afriteck.pms.stock.api.setup.ItemView;
import rw.afriteck.pms.stock.api.setup.RecipeSummary;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.PageView;
import rw.afriteck.pms.web.support.UiUser;

import java.util.*;

/**
 * Setup: the menu items of a restaurant. The list service returns every item (despite its name), so inactive
 * items show up and can be re-activated; filtering and paging are done here because a menu is small.
 * <p>
 * Price: only a user with MENU_PRICE_MANAGE can change the price of an existing item. Without it the submitted
 * price is ignored and the current one is kept, because the service's {@code update} overwrites it.
 * <p>
 * Stock link: an item either does not track stock, or points at a stock item or a recipe. The stock catalog is
 * hotel-wide and is read here through the stock module's public API (items by search, so a large catalog is fine).
 */
@Controller
@RequestMapping(SetupSupport.BASE + "/menu")
@RequiredArgsConstructor
class MenuSetupController {

    private static final int PAGE_SIZE = 20;

    private final SetupScope scope;
    private final MenuMasterService menu;
    private final MenuCategoryService categories;
    private final RestaurantService restaurants;
    private final CatalogSetupApi stockCatalog;
    private final RecipeSetupApi recipes;
    private final UiUser uiUser;

    record Row(MenuMasterResponse item, String categoryName) {}

    @GetMapping
    @PreAuthorize(RestaurantPermissions.Has.SETUP_VIEW)
    String list(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                @RequestParam(required = false) UUID restaurantId, @RequestParam(required = false) String q,
                @RequestParam(required = false) UUID categoryId, @RequestParam(required = false) String status,
                @RequestParam(defaultValue = "0") int page, Model model) {
        SetupScope.Scope s = scope.resolve(me, branchId, restaurantId);
        model.addAttribute("scope", s);
        model.addAttribute("canManage", uiUser.has(RestaurantPermissions.Code.SETUP_MANAGE));
        model.addAttribute("q", q);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("status", status);

        List<MenuCategoryResponse> cats = s.restaurant() == null ? List.of() : categoriesOf(s.restaurantId());
        model.addAttribute("categories", cats);

        List<Row> rows = List.of();
        if (s.restaurant() != null) {
            Map<UUID, String> names = new HashMap<>();
            cats.forEach(c -> names.put(c.id(), c.name()));
            String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
            ERecordStatus wanted = "ACTIVE".equals(status) ? ERecordStatus.ACTIVE
                    : "INACTIVE".equals(status) ? ERecordStatus.INACTIVE : null;
            rows = menu.findByRestaurantAndActive(s.restaurantId(), PageRequest.of(0, 1000, Sort.by("menuItemName")))
                    .getContent().stream()
                    .filter(i -> needle.isEmpty() || i.menuItemName().toLowerCase(Locale.ROOT).contains(needle))
                    .filter(i -> categoryId == null || categoryId.equals(i.menuCategoryId()))
                    .filter(i -> wanted == null || i.status() == wanted)
                    .sorted(Comparator.comparing((MenuMasterResponse i) -> names.getOrDefault(i.menuCategoryId(), ""), String.CASE_INSENSITIVE_ORDER)
                            .thenComparing(MenuMasterResponse::menuItemName, String.CASE_INSENSITIVE_ORDER))
                    .map(i -> new Row(i, names.get(i.menuCategoryId())))
                    .toList();
        }
        int p = Math.max(0, page);
        int from = Math.min(p * PAGE_SIZE, rows.size());
        var slice = new PageImpl<>(rows.subList(from, Math.min(from + PAGE_SIZE, rows.size())),
                PageRequest.of(p, PAGE_SIZE), rows.size());
        model.addAttribute("page", PageView.of(slice, r -> r));
        return "setup/menu";
    }

    @GetMapping("/new")
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String newForm(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                   @RequestParam(required = false) UUID restaurantId, Model model, RedirectAttributes redirect) {
        SetupScope.Scope s = scope.resolve(me, branchId, restaurantId);
        if (s.restaurant() == null) {
            redirect.addFlashAttribute("flash", Flash.error(s.branch() == null ? "setup.pickBranch" : "setup.noRestaurant"));
            return SetupSupport.redirect("/restaurants", s.branchId(), null);
        }
        List<MenuCategoryResponse> cats = categoriesOf(s.restaurantId());
        if (cats.isEmpty()) {
            redirect.addFlashAttribute("flash", Flash.error("setup.menu.needCategory"));
            return SetupSupport.redirect("/categories", s.branchId(), s.restaurantId());
        }
        model.addAttribute("scope", s);
        formModel(model, new MenuItemForm(), cats, false, null);
        return "setup/menu-item-form";
    }

    @PostMapping
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String create(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                  @RequestParam UUID restaurantId, @Valid @ModelAttribute("form") MenuItemForm form, BindingResult result,
                  Model model, RedirectAttributes redirect) {
        SetupScope.Scope s = scope.resolve(me, branchId, restaurantId);
        SetupScope.requireRestaurant(s, restaurantId);
        List<MenuCategoryResponse> cats = categoriesOf(restaurantId);
        requireCategoryOf(cats, form, result);
        checkStockLink(form, result);
        if (!result.hasErrors()) {
            try {
                menu.register(request(form));
                redirect.addFlashAttribute("flash", Flash.success("setup.menu.created", form.getMenuItemName()));
                return SetupSupport.redirect("/menu", s.branchId(), restaurantId);
            } catch (DataIntegrityViolationException | BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        model.addAttribute("scope", s);
        formModel(model, form, cats, false, null);
        return "setup/menu-item-form";
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String editForm(@PathVariable UUID id, Model model) {
        MenuMasterResponse i = menu.findOne(id);                       // branch-checked by the service
        MenuItemForm form = new MenuItemForm();
        form.setMenuItemName(i.menuItemName());
        form.setUnitPrice(i.unitPrice());
        form.setMenuItemType(i.menuItemType());
        form.setPackageType(i.packageType());
        form.setMenuCategoryId(i.menuCategoryId());
        form.setTrackInventory(i.trackInventory());
        form.setStockItemId(i.stockItemId());
        form.setRecipeId(i.recipeId());
        form.setStockSource(i.recipeId() != null ? "RECIPE" : "ITEM");
        editModel(model, i, form);
        return "setup/menu-item-form";
    }

    @PostMapping("/{id}")
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String update(@PathVariable UUID id, @Valid @ModelAttribute("form") MenuItemForm form, BindingResult result,
                  Model model, RedirectAttributes redirect) {
        MenuMasterResponse current = menu.findOne(id);
        RestaurantResponse r = restaurantOf(current);
        if (!uiUser.has(RestaurantPermissions.Code.MENU_PRICE_MANAGE)) {
            form.setUnitPrice(current.unitPrice());                    // not allowed to change it: keep the current price
        }
        List<MenuCategoryResponse> cats = categoriesOf(r.id());
        requireCategoryOf(cats, form, result);
        checkStockLink(form, result);
        if (!result.hasErrors()) {
            try {
                menu.update(id, request(form));
                redirect.addFlashAttribute("flash", Flash.success("common.saved"));
                return SetupSupport.redirect("/menu", r.hotelBranchId(), r.id());
            } catch (DataIntegrityViolationException | BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        editModel(model, current, form);
        return "setup/menu-item-form";
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String activate(@PathVariable UUID id, Model model) {
        return row(menu.activate(id), model);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String deactivate(@PathVariable UUID id, Model model) {
        return row(menu.deactivate(id), model);
    }

    /** {@code <option>} list for the stock pickers in the form (typeahead; at most 30 entries). */
    @GetMapping("/stock-options")
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String stockOptions(@RequestParam(defaultValue = "ITEM") String source, @RequestParam(required = false) String q,
                        @RequestParam(required = false) UUID selected, Model model) {
        List<Map.Entry<UUID, String>> options = new ArrayList<>();
        if ("RECIPE".equals(source)) {
            recipes.recipes(q, true, 0, 30).items().forEach(rc -> options.add(Map.entry(rc.id(), rc.name())));
        } else {
            stockCatalog.searchItems(new ItemSearch(q, null, null, true), 0, 30).items()
                    .forEach(it -> options.add(Map.entry(it.id(), it.name() + " (" + it.code() + ")")));
        }
        model.addAttribute("options", options);
        model.addAttribute("selected", selected);
        return "setup/menu-item-form :: stockOptions";
    }

    // ---------------------------------------------------------------------------------------------

    private String row(MenuMasterResponse i, Model model) {
        String cat = null;
        try {
            cat = categories.findOne(i.menuCategoryId()).name();
        } catch (RuntimeException ignored) { /* the row still renders without the category name */ }
        model.addAttribute("row", new Row(i, cat));
        model.addAttribute("canManage", true);
        return "setup/menu :: row";
    }

    private CreateMenuMasterRequest request(MenuItemForm f) {
        boolean track = f.isTrackInventory();
        boolean byRecipe = track && "RECIPE".equals(f.getStockSource());
        return new CreateMenuMasterRequest(f.getMenuItemName(), f.getUnitPrice(), f.getMenuItemType(), f.getPackageType(),
                f.getMenuCategoryId(), track && !byRecipe ? f.getStockItemId() : null, byRecipe ? f.getRecipeId() : null, track);
    }

    private static void requireCategoryOf(List<MenuCategoryResponse> cats, MenuItemForm form, BindingResult result) {
        if (form.getMenuCategoryId() != null && cats.stream().noneMatch(c -> c.id().equals(form.getMenuCategoryId()))) {
            result.rejectValue("menuCategoryId", "setup.menu.category.invalid", "Choose a category of this restaurant");
        }
    }

    private static void checkStockLink(MenuItemForm f, BindingResult result) {
        if (!f.isTrackInventory()) return;
        if ("RECIPE".equals(f.getStockSource())) {
            if (f.getRecipeId() == null) result.rejectValue("recipeId", "setup.menu.recipe.required", "Choose a recipe");
        } else if (f.getStockItemId() == null) {
            result.rejectValue("stockItemId", "setup.menu.stockItem.required", "Choose a stock item");
        }
    }

    private List<MenuCategoryResponse> categoriesOf(UUID restaurantId) {
        return categories.findByRestaurant(restaurantId, PageRequest.of(0, 500)).getContent().stream()
                .sorted(Comparator.comparing((MenuCategoryResponse c) -> c.displayOrder() == null ? Integer.MAX_VALUE : c.displayOrder())
                        .thenComparing(MenuCategoryResponse::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private RestaurantResponse restaurantOf(MenuMasterResponse i) {
        UUID restaurantId = categories.findOne(i.menuCategoryId()).restaurantId();
        return restaurants.findOne(restaurantId);
    }

    private void formModel(Model model, MenuItemForm form, List<MenuCategoryResponse> cats, boolean editing, MenuMasterResponse item) {
        model.addAttribute("form", form);
        model.addAttribute("categories", cats);
        model.addAttribute("types", EMenuItemType.values());
        model.addAttribute("packages", EPackageType.values());
        model.addAttribute("editing", editing);
        model.addAttribute("canChangePrice", !editing || uiUser.has(RestaurantPermissions.Code.MENU_PRICE_MANAGE));
        model.addAttribute("item", item);
        model.addAttribute("stockItemLabel", stockItemLabel(form));
        model.addAttribute("recipeLabel", recipeLabel(form));
    }

    private void editModel(Model model, MenuMasterResponse i, MenuItemForm form) {
        RestaurantResponse r = restaurantOf(i);
        model.addAttribute("restaurant", r);
        formModel(model, form, categoriesOf(r.id()), true, i);
    }

    /** Name of the currently linked stock item, so the picker can show it before any search. */
    private String stockItemLabel(MenuItemForm f) {
        if (f.getStockItemId() == null) return null;
        try {
            ItemView v = stockCatalog.item(f.getStockItemId());
            return v.name() + " (" + v.code() + ")";
        } catch (RuntimeException e) {
            return null;
        }
    }

    private String recipeLabel(MenuItemForm f) {
        if (f.getRecipeId() == null) return null;
        return recipes.recipes(null, false, 0, 200).items().stream()
                .filter(rc -> rc.id().equals(f.getRecipeId())).map(RecipeSummary::name).findFirst().orElse(null);
    }
}

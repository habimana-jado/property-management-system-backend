package rw.afriteck.pms.web.setup;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.restaurant.dtos.CreateMenuCategoryRequest;
import rw.afriteck.pms.restaurant.dtos.MenuCategoryResponse;
import rw.afriteck.pms.restaurant.dtos.RestaurantResponse;
import rw.afriteck.pms.restaurant.security.RestaurantPermissions;
import rw.afriteck.pms.restaurant.service.MenuCategoryService;
import rw.afriteck.pms.restaurant.service.RestaurantService;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.UiUser;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Setup: menu categories of a restaurant. A category has no active flag and no delete in the service, so this screen
 * can only add and edit. {@code findByRestaurant} does not check the branch, hence the id is matched against the scope first.
 */
@Controller
@RequestMapping(SetupSupport.BASE + "/categories")
@RequiredArgsConstructor
class CategorySetupController {

    private final SetupScope scope;
    private final MenuCategoryService categories;
    private final RestaurantService restaurants;
    private final UiUser uiUser;

    @GetMapping
    @PreAuthorize(RestaurantPermissions.Has.SETUP_VIEW)
    String list(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                @RequestParam(required = false) UUID restaurantId, Model model) {
        SetupScope.Scope s = scope.resolve(me, branchId, restaurantId);
        model.addAttribute("scope", s);
        model.addAttribute("categories", s.restaurant() == null ? List.of() : categoriesOf(s.restaurantId()));
        model.addAttribute("canManage", uiUser.has(RestaurantPermissions.Code.SETUP_MANAGE));
        return "setup/categories";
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
        model.addAttribute("scope", s);
        model.addAttribute("form", new CategoryForm());
        model.addAttribute("editing", false);
        return "setup/category-form";
    }

    @PostMapping
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String create(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                  @RequestParam UUID restaurantId, @Valid @ModelAttribute("form") CategoryForm form, BindingResult result,
                  Model model, RedirectAttributes redirect) {
        SetupScope.Scope s = scope.resolve(me, branchId, restaurantId);
        SetupScope.requireRestaurant(s, restaurantId);
        if (form.getName() != null && categoriesOf(restaurantId).stream()
                .anyMatch(c -> SetupSupport.sameName(c.name(), form.getName()))) {
            result.rejectValue("name", "setup.duplicate.name", "This name is already used");
        }
        if (!result.hasErrors()) {
            try {
                categories.register(new CreateMenuCategoryRequest(form.getName(), restaurantId, form.getDisplayOrder()));
                redirect.addFlashAttribute("flash", Flash.success("setup.category.created", form.getName()));
                return SetupSupport.redirect("/categories", s.branchId(), restaurantId);
            } catch (DataIntegrityViolationException e) {
                if (!SetupSupport.rejectDuplicate(e, result)) throw e;
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        model.addAttribute("scope", s);
        model.addAttribute("editing", false);
        return "setup/category-form";
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String editForm(@PathVariable UUID id, Model model) {
        MenuCategoryResponse c = categories.findOne(id);               // branch-checked by the service
        CategoryForm form = new CategoryForm();
        form.setName(c.name());
        form.setDisplayOrder(c.displayOrder());
        editModel(model, c, form);
        return "setup/category-form";
    }

    @PostMapping("/{id}")
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String update(@PathVariable UUID id, @Valid @ModelAttribute("form") CategoryForm form, BindingResult result,
                  Model model, RedirectAttributes redirect) {
        MenuCategoryResponse c = categories.findOne(id);
        RestaurantResponse r = restaurants.findOne(c.restaurantId());
        if (form.getName() != null && categoriesOf(c.restaurantId()).stream()
                .anyMatch(o -> !o.id().equals(id) && SetupSupport.sameName(o.name(), form.getName()))) {
            result.rejectValue("name", "setup.duplicate.name", "This name is already used");
        }
        if (!result.hasErrors()) {
            try {
                categories.update(id, new CreateMenuCategoryRequest(form.getName(), c.restaurantId(), form.getDisplayOrder()));
                redirect.addFlashAttribute("flash", Flash.success("common.saved"));
                return SetupSupport.redirect("/categories", r.hotelBranchId(), r.id());
            } catch (DataIntegrityViolationException e) {
                if (!SetupSupport.rejectDuplicate(e, result)) throw e;
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        editModel(model, c, form);
        return "setup/category-form";
    }

    private List<MenuCategoryResponse> categoriesOf(UUID restaurantId) {
        return categories.findByRestaurant(restaurantId, PageRequest.of(0, 500)).getContent().stream()
                .sorted(Comparator.comparing((MenuCategoryResponse c) -> c.displayOrder() == null ? Integer.MAX_VALUE : c.displayOrder())
                        .thenComparing(MenuCategoryResponse::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private void editModel(Model model, MenuCategoryResponse c, CategoryForm form) {
        model.addAttribute("form", form);
        model.addAttribute("category", c);
        model.addAttribute("restaurant", restaurants.findOne(c.restaurantId()));
        model.addAttribute("editing", true);
    }
}

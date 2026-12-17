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
import rw.afriteck.pms.common.exception.ResourceNotFoundException;
import rw.afriteck.pms.restaurant.dtos.CreateRestaurantRequest;
import rw.afriteck.pms.restaurant.dtos.RestaurantResponse;
import rw.afriteck.pms.restaurant.security.RestaurantPermissions;
import rw.afriteck.pms.restaurant.service.RestaurantService;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.UiUser;

import java.util.UUID;

/** Setup: the restaurants of a branch. Code is fixed at creation; name and TIN can be corrected later. */
@Controller
@RequestMapping(SetupSupport.BASE + "/restaurants")
@RequiredArgsConstructor
class RestaurantSetupController {

    private final SetupScope scope;
    private final RestaurantService restaurants;
    private final UiUser uiUser;

    @GetMapping
    @PreAuthorize(RestaurantPermissions.Has.SETUP_VIEW)
    String list(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId, Model model) {
        model.addAttribute("scope", scope.resolve(me, branchId, null));
        model.addAttribute("canManage", uiUser.has(RestaurantPermissions.Code.SETUP_MANAGE));
        return "setup/restaurants";
    }

    @GetMapping("/new")
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String newForm(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                   Model model, RedirectAttributes redirect) {
        SetupScope.Scope s = scope.resolve(me, branchId, null);
        if (s.branch() == null) {
            redirect.addFlashAttribute("flash", Flash.error("setup.pickBranch"));
            return SetupSupport.redirect("/restaurants", null, null);
        }
        model.addAttribute("scope", s);
        model.addAttribute("form", new RestaurantForm());
        model.addAttribute("editing", false);
        return "setup/restaurant-form";
    }

    @PostMapping
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String create(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                  @Valid @ModelAttribute("form") RestaurantForm form, BindingResult result,
                  Model model, RedirectAttributes redirect) {
        SetupScope.Scope s = scope.resolve(me, branchId, null);
        if (s.branch() == null) throw new ResourceNotFoundException("Hotel Branch", branchId);

        if (form.getRestaurantCode() == null && !result.hasFieldErrors("restaurantCode")) {
            result.rejectValue("restaurantCode", "NotBlank", "must not be blank");
        }
        if (form.getRestaurantName() != null && s.restaurants().stream()
                .anyMatch(r -> SetupSupport.sameName(r.restaurantName(), form.getRestaurantName()))) {
            result.rejectValue("restaurantName", "setup.duplicate.name", "This name is already used in the branch");
        }
        if (!result.hasErrors()) {
            try {
                restaurants.create(new CreateRestaurantRequest(form.getRestaurantName(), form.getTinNumber(),
                        form.getRestaurantCode(), s.branch().id()));
                redirect.addFlashAttribute("flash", Flash.success("setup.restaurant.created", form.getRestaurantName()));
                return SetupSupport.redirect("/restaurants", s.branch().id(), null);
            } catch (DataIntegrityViolationException e) {
                if (!SetupSupport.rejectDuplicate(e, result)) throw e;
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        model.addAttribute("scope", s);
        model.addAttribute("editing", false);
        return "setup/restaurant-form";
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String editForm(@PathVariable UUID id, Model model) {
        RestaurantResponse r = restaurants.findOne(id);
        RestaurantForm form = new RestaurantForm();
        form.setRestaurantName(r.restaurantName());
        form.setTinNumber(r.tinNumber());
        model.addAttribute("form", form);
        model.addAttribute("restaurant", r);
        model.addAttribute("editing", true);
        return "setup/restaurant-form";
    }

    @PostMapping("/{id}")
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String update(@PathVariable UUID id, @Valid @ModelAttribute("form") RestaurantForm form, BindingResult result,
                  Model model, RedirectAttributes redirect) {
        RestaurantResponse current = restaurants.findOne(id);           // branch-checked by the service
        form.setRestaurantCode(null);                                    // the code is never changed
        if (form.getRestaurantName() != null && restaurants
                .findByHotelBranchId(current.hotelBranchId(), PageRequest.of(0, 100)).getContent().stream()
                .anyMatch(r -> !r.id().equals(id) && SetupSupport.sameName(r.restaurantName(), form.getRestaurantName()))) {
            result.rejectValue("restaurantName", "setup.duplicate.name", "This name is already used in the branch");
        }
        if (!result.hasErrors()) {
            try {
                // restaurantCode must be null on update: the service rejects a code
                restaurants.update(id, new CreateRestaurantRequest(form.getRestaurantName(), form.getTinNumber(),
                        null, current.hotelBranchId()));
                redirect.addFlashAttribute("flash", Flash.success("common.saved"));
                return SetupSupport.redirect("/restaurants", current.hotelBranchId(), null);
            } catch (DataIntegrityViolationException e) {
                if (!SetupSupport.rejectDuplicate(e, result)) throw e;
            } catch (BusinessException e) {
                result.reject("setup.rule", e.getMessage());
            }
        }
        model.addAttribute("restaurant", current);
        model.addAttribute("editing", true);
        return "setup/restaurant-form";
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String activate(@PathVariable UUID id, Model model) {
        return row(restaurants.activate(id), model);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize(RestaurantPermissions.Has.SETUP_MANAGE)
    String deactivate(@PathVariable UUID id, Model model) {
        return row(restaurants.deactivate(id), model);
    }

    private String row(RestaurantResponse r, Model model) {
        model.addAttribute("r", r);
        model.addAttribute("canManage", true);
        return "setup/restaurants :: row";
    }
}

package rw.afriteck.pms.web.stock;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.restaurant.dtos.RestaurantResponse;
import rw.afriteck.pms.restaurant.service.RestaurantService;
import rw.afriteck.pms.stock.api.StructureSetupApi;
import rw.afriteck.pms.stock.api.enums.EOutletType;
import rw.afriteck.pms.stock.api.enums.EStoreType;
import rw.afriteck.pms.stock.api.setup.AssignmentCommand;
import rw.afriteck.pms.stock.api.setup.AssignmentView;
import rw.afriteck.pms.stock.api.setup.StoreView;
import rw.afriteck.pms.stock.web.security.StockPermissions;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.UiUser;

import java.util.*;

/**
 * Which store serves which restaurant. A restaurant's DEFAULT store is the one its sales take stock from,
 * so a restaurant without an assignment deducts nothing. (POS terminals are not covered here yet.)
 */
@Controller
@RequestMapping("/stock/assignments")
@RequiredArgsConstructor
class StockAssignmentController {

    private final StructureSetupApi structure;
    private final RestaurantService restaurants;
    private final UiUser uiUser;

    @GetMapping
    @PreAuthorize(StockPermissions.Has.VIEW)
    String list(@RequestAttribute(StockScopeInterceptor.ATTR) StockScope scope, Model model) {
        model.addAttribute("stockScope", scope);
        model.addAttribute("branchBound", scope.hasBranch());
        if (scope.hasBranch()) {
            List<StoreView> stores = structure.stores(false).stream().filter(s -> s.storeType() != EStoreType.DAMAGED).toList();
            List<OutletRow> rows = restaurantsOf(scope).stream()
                    .map(r -> new OutletRow(r, structure.assignmentsForOutlet(EOutletType.RESTAURANT, r.id()).stream()
                            .filter(AssignmentView::active).toList()))
                    .toList();
            model.addAttribute("rows", rows);
            model.addAttribute("stores", stores);
        }
        model.addAttribute("canManage", scope.hasBranch() && uiUser.has(StockPermissions.Code.STORE_MANAGE));
        return "stock/assignments";
    }

    @PostMapping
    @PreAuthorize(StockPermissions.Has.STORE_MANAGE)
    String assign(@RequestAttribute(StockScopeInterceptor.ATTR) StockScope scope, @RequestParam UUID restaurantId,
                  @RequestParam UUID storeId, @RequestParam(defaultValue = "false") boolean makeDefault, RedirectAttributes redirect) {
        if (restaurantsOf(scope).stream().noneMatch(r -> r.id().equals(restaurantId))) {      // only restaurants of the selected branch
            redirect.addFlashAttribute("flash", Flash.errorText("Restaurant not found"));
            return "redirect:/stock/assignments";
        }
        return run(redirect, () -> structure.assign(new AssignmentCommand(storeId, EOutletType.RESTAURANT, restaurantId, makeDefault)),
                "stock.assign.done");
    }

    @PostMapping("/{id}/default")
    @PreAuthorize(StockPermissions.Has.STORE_MANAGE)
    String makeDefault(@PathVariable UUID id, RedirectAttributes redirect) {
        return run(redirect, () -> structure.makeDefault(id), "stock.assign.defaultSet");
    }

    @PostMapping("/{id}/unassign")
    @PreAuthorize(StockPermissions.Has.STORE_MANAGE)
    String unassign(@PathVariable UUID id, RedirectAttributes redirect) {
        return run(redirect, () -> structure.unassign(id), "stock.assign.removed");
    }

    private String run(RedirectAttributes redirect, Runnable action, String successKey) {
        try {
            action.run();
            redirect.addFlashAttribute("flash", Flash.success(successKey));
        } catch (BusinessException e) {
            redirect.addFlashAttribute("flash", Flash.errorText(e.getMessage()));
        }
        return "redirect:/stock/assignments";
    }

    private List<RestaurantResponse> restaurantsOf(StockScope scope) {
        return restaurants.findByHotelBranchId(scope.branch().id(), PageRequest.of(0, 100, Sort.by("restaurantName"))).getContent()
                .stream().sorted(Comparator.comparing(RestaurantResponse::restaurantName, String.CASE_INSENSITIVE_ORDER)).toList();
    }
}

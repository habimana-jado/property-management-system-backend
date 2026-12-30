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
import rw.afriteck.pms.pos.dtos.POSTerminalResponse;
import rw.afriteck.pms.pos.service.POSTerminalService;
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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Which store serves which outlet (a restaurant or a POS terminal). An outlet's DEFAULT store is the one its sales
 * take stock from, so an outlet without an assignment cannot sell stock-tracked items.
 */
@Controller
@RequestMapping("/stock/assignments")
@RequiredArgsConstructor
class StockAssignmentController {

    private final StructureSetupApi structure;
    private final RestaurantService restaurants;
    private final POSTerminalService terminals;
    private final UiUser uiUser;

    @GetMapping
    @PreAuthorize(StockPermissions.Has.VIEW)
    String list(@RequestAttribute(StockScopeInterceptor.ATTR) StockScope scope, Model model) {
        model.addAttribute("stockScope", scope);
        model.addAttribute("branchBound", scope.hasBranch());
        if (scope.hasBranch()) {
            List<StoreView> stores = structure.stores(false).stream().filter(s -> s.storeType() != EStoreType.DAMAGED).toList();
            List<OutletRow> rows = outletsOf(scope);
            model.addAttribute("rows", rows);
            model.addAttribute("stores", stores);
        }
        model.addAttribute("canManage", scope.hasBranch() && uiUser.has(StockPermissions.Code.STORE_MANAGE));
        return "stock/assignments";
    }

    @PostMapping
    @PreAuthorize(StockPermissions.Has.STORE_MANAGE)
    String assign(@RequestAttribute(StockScopeInterceptor.ATTR) StockScope scope, @RequestParam EOutletType outletType,
                  @RequestParam UUID outletId, @RequestParam UUID storeId,
                  @RequestParam(defaultValue = "false") boolean makeDefault, RedirectAttributes redirect) {
        boolean inBranch = outletsOf(scope).stream().anyMatch(o -> o.outletType() == outletType && o.id().equals(outletId));
        if (!inBranch) {                                                  // only outlets of the selected branch
            redirect.addFlashAttribute("flash", Flash.errorText("Outlet not found"));
            return "redirect:/stock/assignments";
        }
        return run(redirect, () -> structure.assign(new AssignmentCommand(storeId, outletType, outletId, makeDefault)),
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
            redirect.addFlashAttribute("flash", Flash.of(e));
        }
        return "redirect:/stock/assignments";
    }

    /** Restaurants first, then POS terminals, each with its active store assignments. */
    private List<OutletRow> outletsOf(StockScope scope) {
        UUID branchId = scope.branch().id();
        List<OutletRow> rows = new ArrayList<>();
        restaurants.findByHotelBranchId(branchId, PageRequest.of(0, 100, Sort.by("restaurantName"))).getContent().stream()
                .sorted(Comparator.comparing(RestaurantResponse::restaurantName, String.CASE_INSENSITIVE_ORDER))
                .forEach(r -> rows.add(row(EOutletType.RESTAURANT, r.id(), r.restaurantName(), "ACTIVE".equals(r.status().name()))));
        terminals.findByHotelBranch(branchId).stream()
                .sorted(Comparator.comparing(POSTerminalResponse::name, String.CASE_INSENSITIVE_ORDER))
                .forEach(t -> rows.add(row(EOutletType.POS_TERMINAL, t.id(), t.code() + " - " + t.name(), "ACTIVE".equals(t.status().name()))));
        return rows;
    }

    private OutletRow row(EOutletType type, UUID id, String name, boolean active) {
        List<AssignmentView> assigned = structure.assignmentsForOutlet(type, id).stream().filter(AssignmentView::active).toList();
        return new OutletRow(type, id, name, active, assigned);
    }
}

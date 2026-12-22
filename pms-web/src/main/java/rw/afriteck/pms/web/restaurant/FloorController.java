package rw.afriteck.pms.web.restaurant;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.common.time.BusinessCalendar;
import rw.afriteck.pms.common.time.DayWindow;
import rw.afriteck.pms.restaurant.dtos.CashierTakings;
import rw.afriteck.pms.restaurant.dtos.TakingsSummary;
import rw.afriteck.pms.restaurant.dtos.TakingsTotals;
import rw.afriteck.pms.restaurant.security.RestaurantPermissions;
import rw.afriteck.pms.restaurant.service.RestaurantTakingsService;
import rw.afriteck.pms.web.support.UiUser;
import rw.afriteck.pms.restaurant.dtos.TableMasterResponse;
import rw.afriteck.pms.restaurant.enums.ETableStatus;
import rw.afriteck.pms.restaurant.service.TableMasterService;
import rw.afriteck.pms.web.support.Htmx;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** The floor: every table of a restaurant, coloured by status. The grid refreshes itself every few seconds. */
@Controller
@RequestMapping("/restaurant")
@RequiredArgsConstructor
class FloorController {

    private final RestaurantScope scope;
    private final TableMasterService tables;
    private final RestaurantTakingsService takings;
    private final BusinessCalendar calendar;
    private final UiUser user;

    @GetMapping({"", "/", "/floor"})
    @PreAuthorize(RestaurantAccess.FLOOR)
    String floor(@AuthenticationPrincipal StaffPrincipal me,
                 @RequestParam(required = false) UUID branchId,
                 @RequestParam(required = false) UUID restaurantId,
                 HttpServletRequest request, Model model) {
        RestaurantScope.Scope s = scope.resolve(me, branchId, restaurantId);
        model.addAttribute("scope", s);
        boolean gridOnly = Htmx.isFragmentRequest(request);            // the grid refresh does not need the takings
        fill(me, s, model, !gridOnly);
        return gridOnly ? "restaurant/floor :: grid" : "restaurant/floor";
    }

    /** The counts and today's takings above the grid; refreshed on its own every few seconds. */
    @GetMapping("/floor/summary")
    @PreAuthorize(RestaurantAccess.FLOOR)
    String summary(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                   @RequestParam(required = false) UUID restaurantId, Model model) {
        RestaurantScope.Scope s = scope.resolve(me, branchId, restaurantId);
        model.addAttribute("scope", s);
        fill(me, s, model, true);
        return "restaurant/floor :: summary";
    }

    private void fill(StaffPrincipal me, RestaurantScope.Scope s, Model model, boolean withTakings) {
        List<TableMasterResponse> grid = List.of();
        if (s.restaurant() != null) {
            grid = tables.findByRestaurantAndActive(s.restaurant().id(), PageRequest.of(0, 500)).getContent().stream()
                    .sorted(Comparator.comparingInt((TableMasterResponse t) -> t.tableNumber().length())
                            .thenComparing(TableMasterResponse::tableNumber, String.CASE_INSENSITIVE_ORDER))
                    .toList();
        }
        model.addAttribute("tables", grid);
        model.addAttribute("free", count(grid, ETableStatus.AVAILABLE));
        model.addAttribute("occupied", count(grid, ETableStatus.OCCUPIED));
        model.addAttribute("billed", count(grid, ETableStatus.BILLED));
        if (withTakings) addTakings(me, s, model);
    }

    /**
     * The signed-in user's own takings for the running business day; someone who may see every cashier's takings also
     * gets the restaurant total. Only the user's own figures are ever put in the model for everybody else.
     */
    private void addTakings(StaffPrincipal me, RestaurantScope.Scope s, Model model) {
        boolean all = user.has(RestaurantPermissions.Code.TAKINGS_VIEW_ALL);
        boolean mine = user.has(RestaurantPermissions.Code.BILL_PAY);
        model.addAttribute("showTakings", s.restaurant() != null && (all || mine));
        model.addAttribute("showAllTakings", all);
        if (s.restaurant() == null || !(all || mine)) {
            return;
        }
        DayWindow day = calendar.today();
        TakingsSummary summary = takings.takings(s.restaurant().id(), day.from(), day.to(), all ? null : me.userId());
        TakingsTotals own = summary.cashiers().stream().filter(c -> me.userId().equals(c.userId()))
                .map(CashierTakings::totals).findFirst().orElse(TakingsTotals.zero());
        model.addAttribute("myTakings", own);
        model.addAttribute("allTakings", summary.total());
        model.addAttribute("dayStart", calendar.dayStart());
    }

    private static long count(List<TableMasterResponse> all, ETableStatus status) {
        return all.stream().filter(t -> t.tableStatus() == status).count();
    }
}

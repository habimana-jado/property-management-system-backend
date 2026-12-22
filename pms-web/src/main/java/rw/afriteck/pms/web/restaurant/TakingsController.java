package rw.afriteck.pms.web.restaurant;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import rw.afriteck.pms.auth.dtos.StaffResponse;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.auth.service.StaffService;
import rw.afriteck.pms.common.time.BusinessCalendar;
import rw.afriteck.pms.common.time.DayWindow;
import rw.afriteck.pms.restaurant.dtos.TakingsSummary;
import rw.afriteck.pms.restaurant.dtos.TakingsTotals;
import rw.afriteck.pms.restaurant.security.RestaurantPermissions;
import rw.afriteck.pms.restaurant.service.RestaurantTakingsService;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Daily takings of a restaurant, one line per cashier, for managers. The day follows the hotel's business-day start
 * and the server time zone (see BusinessCalendar). A date picks an earlier day.
 */
@Controller
@RequestMapping("/restaurant/takings")
@RequiredArgsConstructor
class TakingsController {

    private final RestaurantScope scope;
    private final RestaurantTakingsService takings;
    private final StaffService staff;
    private final BusinessCalendar calendar;

    @GetMapping
    @PreAuthorize(RestaurantPermissions.Has.TAKINGS_VIEW_ALL)
    String page(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                @RequestParam(required = false) UUID restaurantId,
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, Model model) {
        RestaurantScope.Scope s = scope.resolve(me, branchId, restaurantId);
        LocalDate today = calendar.today().date();
        LocalDate day = date == null || date.isAfter(today) ? today : date;
        DayWindow window = calendar.of(day);

        model.addAttribute("scope", s);
        model.addAttribute("date", day);
        model.addAttribute("isToday", day.equals(today));
        model.addAttribute("dayStart", calendar.dayStart());
        model.addAttribute("windowFrom", window.from());
        model.addAttribute("windowTo", window.to());
        model.addAttribute("rows", List.<TakingsRow>of());
        model.addAttribute("total", TakingsTotals.zero());

        if (s.restaurant() != null) {
            TakingsSummary summary = takings.takings(s.restaurant().id(), window.from(), window.to(), null);
            Map<UUID, String> names = namesOf(s);
            model.addAttribute("rows", summary.cashiers().stream()
                    .map(c -> new TakingsRow(c.userId() == null ? null : names.get(c.userId()), c.totals()))
                    .toList());
            model.addAttribute("total", summary.total());
        }
        return "restaurant/takings";
    }

    /** Cashier names by user id; a hotel-wide caller gets the whole hotel, a branch-bound one only its branch. */
    private Map<UUID, String> namesOf(RestaurantScope.Scope s) {
        Map<UUID, String> names = new HashMap<>();
        for (StaffResponse r : staff.listStaff(s.branch() == null ? null : s.branch().id())) {
            if (r.userId() != null) {
                names.put(r.userId(), (r.firstName() + " " + r.lastName()).trim());
            }
        }
        return names;
    }
}

package rw.afriteck.pms.web.restaurant;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.restaurant.dtos.BillDetailResponse;
import rw.afriteck.pms.restaurant.dtos.BillSearchCriteria;
import rw.afriteck.pms.restaurant.dtos.RestaurantResponse;
import rw.afriteck.pms.restaurant.enums.EBillStatus;
import rw.afriteck.pms.restaurant.security.RestaurantPermissions;
import rw.afriteck.pms.restaurant.service.TableBillService;
import rw.afriteck.pms.web.support.PageView;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

/**
 * Bill history: every bill of the restaurants the signed-in account may see, newest first, and one bill in full
 * (lines including voided ones, payments, how it was closed). A branch-bound account only ever sees its own branch
 * (the service enforces it); a hotel-wide account sees all branches or filters by one.
 */
@Controller
@RequestMapping("/restaurant/bills")
@RequiredArgsConstructor
class BillHistoryController {

    private static final int PAGE_SIZE = 25;

    private final TableBillService bills;
    private final RestaurantScope scope;

    @GetMapping
    @PreAuthorize(RestaurantPermissions.Has.BILL_VIEW)
    String list(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                @RequestParam(required = false) UUID restaurantId, @RequestParam(required = false) EBillStatus status,
                @RequestParam(required = false) String q, @RequestParam(defaultValue = "today") String range,
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                @RequestParam(defaultValue = "0") int page, Model model) {

        RestaurantScope.Scope s = scope.resolve(me, branchId, restaurantId);
        UUID chosenRestaurant = restaurantId != null && s.restaurants().stream().anyMatch(r -> r.id().equals(restaurantId))
                ? restaurantId : null;                                         // "all restaurants" unless one of the branch's is asked for

        LocalDate today = LocalDate.now();
        LocalDate effFrom = from;
        LocalDate effTo = to;
        if (from == null && to == null) {                                      // no dates typed: use the quick range
            switch (range) {
                case "7" -> { effFrom = today.minusDays(6); effTo = today; }
                case "30" -> { effFrom = today.minusDays(29); effTo = today; }
                case "all" -> { }
                default -> { effFrom = today; effTo = today; }
            }
        }
        ZoneId zone = ZoneId.systemDefault();
        Instant fromInstant = effFrom == null ? null : effFrom.atStartOfDay(zone).toInstant();
        Instant toInstant = effTo == null ? null : effTo.plusDays(1).atStartOfDay(zone).toInstant();

        var result = bills.searchBills(new BillSearchCriteria(s.branch() == null ? null : s.branch().id(), chosenRestaurant,
                status, fromInstant, toInstant, q), PageRequest.of(Math.max(0, page), PAGE_SIZE));

        model.addAttribute("page", PageView.of(result, b -> b));
        model.addAttribute("branches", s.branches());
        model.addAttribute("branchLocked", s.branchLocked());
        model.addAttribute("branch", s.branch());
        model.addAttribute("restaurants", s.restaurants());
        model.addAttribute("restaurantId", chosenRestaurant);
        model.addAttribute("statuses", EBillStatus.values());
        model.addAttribute("status", status);
        model.addAttribute("q", q);
        model.addAttribute("range", range);
        model.addAttribute("from", effFrom);
        model.addAttribute("to", effTo);
        model.addAttribute("typedDates", from != null || to != null);
        return "restaurant/bills";
    }

    @GetMapping("/{id}")
    @PreAuthorize(RestaurantPermissions.Has.BILL_VIEW)
    String detail(@PathVariable UUID id, Model model) {
        BillDetailResponse bill = bills.getBillDetail(id);                      // branch-checked
        model.addAttribute("bill", bill);
        model.addAttribute("tableOpen", bill.remainingBalance().signum() > 0);
        return "restaurant/bill";
    }
}

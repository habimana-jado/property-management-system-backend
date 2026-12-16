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

    @GetMapping({"", "/", "/floor"})
    @PreAuthorize(RestaurantAccess.FLOOR)
    String floor(@AuthenticationPrincipal StaffPrincipal me,
                 @RequestParam(required = false) UUID branchId,
                 @RequestParam(required = false) UUID restaurantId,
                 HttpServletRequest request, Model model) {
        RestaurantScope.Scope s = scope.resolve(me, branchId, restaurantId);
        model.addAttribute("scope", s);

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

        return Htmx.isFragmentRequest(request) ? "restaurant/floor :: grid" : "restaurant/floor";
    }

    private static long count(List<TableMasterResponse> all, ETableStatus status) {
        return all.stream().filter(t -> t.tableStatus() == status).count();
    }
}

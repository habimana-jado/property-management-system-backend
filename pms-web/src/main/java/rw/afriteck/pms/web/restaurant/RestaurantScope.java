package rw.afriteck.pms.web.restaurant;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.common.security.BranchAccessGuard;
import rw.afriteck.pms.property.dtos.HotelBranchResponse;
import rw.afriteck.pms.property.service.HotelBranchService;
import rw.afriteck.pms.restaurant.dtos.RestaurantResponse;
import rw.afriteck.pms.restaurant.service.RestaurantService;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Works out which branch and restaurant a screen is about.
 * A branch-bound account is locked to its own branch (the token decides, never the request).
 * A hotel-wide account picks a branch; with exactly one branch it is chosen automatically.
 */
@Component
@RequiredArgsConstructor
class RestaurantScope {

    private final BranchAccessGuard guard;
    private final HotelBranchService branches;
    private final RestaurantService restaurants;

    record Scope(List<HotelBranchResponse> branches, boolean branchLocked, HotelBranchResponse branch,
                 List<RestaurantResponse> restaurants, RestaurantResponse restaurant) {}

    Scope resolve(StaffPrincipal me, UUID branchId, UUID restaurantId) {
        List<HotelBranchResponse> all = branches.findByHotelAndActive(me.hotelId(), PageRequest.of(0, 100)).getContent();
        Optional<UUID> locked = guard.restrictedBranchId();

        HotelBranchResponse branch;
        if (locked.isPresent()) {
            branch = byId(all, locked.get());
        } else if (branchId != null) {
            branch = byId(all, branchId);
        } else {
            branch = all.size() == 1 ? all.getFirst() : null;
        }

        List<RestaurantResponse> rs = branch == null ? List.of()
                : restaurants.findByHotelBranchAndActive(branch.id(), PageRequest.of(0, 50)).getContent().stream()
                        .sorted(Comparator.comparing(RestaurantResponse::restaurantName, String.CASE_INSENSITIVE_ORDER))
                        .toList();

        RestaurantResponse restaurant = null;
        if (restaurantId != null) {
            restaurant = rs.stream().filter(r -> r.id().equals(restaurantId)).findFirst().orElse(null);
        }
        if (restaurant == null && !rs.isEmpty()) {
            restaurant = rs.getFirst();
        }
        return new Scope(all, locked.isPresent(), branch, rs, restaurant);
    }

    private static HotelBranchResponse byId(List<HotelBranchResponse> all, UUID id) {
        return all.stream().filter(b -> b.id().equals(id)).findFirst().orElse(null);
    }
}

package rw.afriteck.pms.web.setup;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.exception.ResourceNotFoundException;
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
 * Which branch and restaurant a SETUP screen is about. Same branch rules as the floor's RestaurantScope
 * (a branch-bound account is locked to its token's branch), but the restaurant list holds every
 * restaurant of the branch, inactive ones included, so they can be edited and re-activated.
 * <p>
 * Several list services (tables, categories, menu items by branch or restaurant) do not check the branch themselves,
 * so every id that comes from a request is first matched against this scope.
 */
@Component
@RequiredArgsConstructor
class SetupScope {

    private final BranchAccessGuard guard;
    private final HotelBranchService branches;
    private final RestaurantService restaurants;

    public record Scope(List<HotelBranchResponse> branches, boolean branchLocked, HotelBranchResponse branch,
                 List<RestaurantResponse> restaurants, RestaurantResponse restaurant) {
        public UUID branchId() { return branch == null ? null : branch.id(); }
        public UUID restaurantId() { return restaurant == null ? null : restaurant.id(); }
    }

    Scope resolve(StaffPrincipal me, UUID branchId, UUID restaurantId) {
        List<HotelBranchResponse> all = branches.findByHotelAndActive(me.hotelId(), PageRequest.of(0, 100)).getContent()
                .stream().sorted(Comparator.comparing(HotelBranchResponse::name, String.CASE_INSENSITIVE_ORDER)).toList();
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
                : restaurants.findByHotelBranchId(branch.id(), PageRequest.of(0, 100, Sort.by("restaurantName"))).getContent()
                        .stream().sorted(Comparator.comparing(RestaurantResponse::restaurantName, String.CASE_INSENSITIVE_ORDER))
                        .toList();

        RestaurantResponse restaurant = null;
        if (restaurantId != null) {
            restaurant = rs.stream().filter(r -> r.id().equals(restaurantId)).findFirst().orElse(null);
        }
        if (restaurant == null && !rs.isEmpty()) {
            restaurant = rs.stream().filter(r -> r.status() == ERecordStatus.ACTIVE).findFirst().orElse(rs.getFirst());
        }
        return new Scope(all, locked.isPresent(), branch, rs, restaurant);
    }

    /** For writes: the restaurant the request names must be one the user may see; anything else looks "not found". */
    static RestaurantResponse requireRestaurant(Scope s, UUID restaurantId) {
        if (s.restaurant() == null || restaurantId == null || !s.restaurant().id().equals(restaurantId)) {
            throw new ResourceNotFoundException("Restaurant", restaurantId);
        }
        return s.restaurant();
    }

    private static HotelBranchResponse byId(List<HotelBranchResponse> all, UUID id) {
        return all.stream().filter(b -> b.id().equals(id)).findFirst().orElse(null);
    }
}

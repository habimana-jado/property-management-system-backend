package rw.afriteck.pms.restaurant.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.exception.ResourceNotFoundException;
import rw.afriteck.pms.common.tenant.TenantContext;
import rw.afriteck.pms.property.model.HotelBranch;
import rw.afriteck.pms.property.repository.HotelBranchRepo;
import rw.afriteck.pms.restaurant.dtos.CreateRestaurantRequest;
import rw.afriteck.pms.restaurant.dtos.MenuItemsByCategoryResponse;
import rw.afriteck.pms.restaurant.dtos.RestaurantResponse;
import rw.afriteck.pms.restaurant.mapper.MenuMasterMapper;
import rw.afriteck.pms.restaurant.mapper.RestaurantMapper;
import rw.afriteck.pms.restaurant.model.BillNumberCounter;
import rw.afriteck.pms.restaurant.model.MenuCategory;
import rw.afriteck.pms.restaurant.model.MenuMaster;
import rw.afriteck.pms.restaurant.model.Restaurant;
import rw.afriteck.pms.restaurant.repository.BillNumberCounterRepo;
import rw.afriteck.pms.restaurant.repository.MenuMasterRepo;
import rw.afriteck.pms.restaurant.repository.RestaurantRepo;
import rw.afriteck.pms.restaurant.service.RestaurantService;

import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RestaurantServiceImpl implements RestaurantService {
    private final RestaurantRepo restaurantRepo;
    private final RestaurantMapper restaurantMapper;
    private final HotelBranchRepo hotelBranchRepo;
    private final BillNumberCounterRepo billNumberCounterRepo;
    private final MenuMasterRepo menuMasterRepo;
    private final MenuMasterMapper menuMasterMapper;
    private final RestaurantBranchAccess branchAccess;
    private final rw.afriteck.pms.restaurant.repository.TableMasterRepo tableMasterRepo;

    @Override
    @Transactional
    public RestaurantResponse create(CreateRestaurantRequest request) {
        TenantContext.require();

        HotelBranch hotelBranch = hotelBranchRepo.findById(request.hotelBranchId())
                .orElseThrow(()->new ResourceNotFoundException("Hotel Branch", request.hotelBranchId()));
        branchAccess.requireBranch(hotelBranch.getId());

        Restaurant restaurant = this.restaurantMapper.toEntity(request);
        restaurant.setHotelBranch(hotelBranch);
        restaurant.setStatus(ERecordStatus.ACTIVE);

        Restaurant response = restaurantRepo.save(restaurant);

        BillNumberCounter counter = new BillNumberCounter();
        counter.setRestaurantId(response.getId());
        counter.setLastNumber(0L);
        billNumberCounterRepo.save(counter);

        return restaurantMapper.toResponse(response);
    }

    @Override
    @Transactional
    public RestaurantResponse update(UUID id, CreateRestaurantRequest restaurantRequest) {
        if (restaurantRequest.restaurantCode() != null) {
            throw new BusinessRuleViolationException("RESTAURANT_CODE_PATCH", "Restaurant code cannot be changed after creation");
        }

        HotelBranch hotelBranch = hotelBranchRepo.findById(restaurantRequest.hotelBranchId())
                .orElseThrow(()->new ResourceNotFoundException("Hotel Branch", restaurantRequest.hotelBranchId()));

        branchAccess.requireBranch(hotelBranch.getId());

        Restaurant restaurant = restaurantRepo.findById(id)
                .orElseThrow(()->new ResourceNotFoundException("Restaurant", id));

        branchAccess.require(restaurant);

        restaurantMapper.updateEntityFromRequest(restaurantRequest, restaurant);

        restaurant.setHotelBranch(hotelBranch);
        return restaurantMapper.toResponse(restaurantRepo.save(restaurant));
    }

    @Transactional(readOnly = true)
    @Override
    public Page<RestaurantResponse> findByHotelBranchId(UUID hotelBranchId, Pageable pageable) {
        return restaurantRepo.findByHotelBranchId(hotelBranchId, pageable)
                .map(restaurantMapper::toResponse);
    }

    @Override
    public RestaurantResponse findOne(UUID restaurantId) {
        Restaurant restaurant = restaurantRepo.findById(restaurantId)
                .orElseThrow(()->new ResourceNotFoundException("Restaurant", restaurantId));
        branchAccess.require(restaurant);

        return restaurantMapper.toResponse(restaurant);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MenuItemsByCategoryResponse> searchMenuItemsGrouped(UUID restaurantId, String keyword) {
        List<MenuMaster> results = (keyword == null || keyword.isBlank())
                ? menuMasterRepo.findAllActiveByRestaurant(restaurantId)
                : menuMasterRepo.searchActiveByRestaurantAndKeyword(restaurantId, keyword.trim());

        Map<MenuCategory, List<MenuMaster>> grouped = results.stream()
                .collect(Collectors.groupingBy(
                        MenuMaster::getMenuCategory,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        return grouped.entrySet().stream()
                .sorted(Comparator
                        .comparing((Map.Entry<MenuCategory, List<MenuMaster>> e) -> e.getKey().getDisplayOrder(),
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(e -> e.getKey().getName()))
                .map(e -> new MenuItemsByCategoryResponse(
                        e.getKey().getName(),
                        e.getValue().stream().map(menuMasterMapper::toSearchResponse).toList()
                ))
                .toList();
    }
    @Override
    public RestaurantResponse activate(UUID restaurantId) {
        Restaurant restaurant = restaurantRepo.findById(restaurantId)
                .orElseThrow(()->new ResourceNotFoundException("Restaurant", restaurantId));

        branchAccess.require(restaurant);

        restaurant.setStatus(ERecordStatus.ACTIVE);
        return restaurantMapper.toResponse(restaurantRepo.save(restaurant));
    }

    @Override
    public RestaurantResponse deactivate(UUID restaurantId) {
        Restaurant restaurant = restaurantRepo.findById(restaurantId)
                .orElseThrow(()->new ResourceNotFoundException("Restaurant", restaurantId));
        branchAccess.require(restaurant);

        if (tableMasterRepo.existsByRestaurantIdAndTableStatusNot(restaurantId,
                rw.afriteck.pms.restaurant.enums.ETableStatus.AVAILABLE)) {
            throw new BusinessRuleViolationException("RESTAURANT_HAS_OPEN_BILLS",
                    "This restaurant has tables with open bills; settle them before deactivating it");
        }
        restaurant.setStatus(ERecordStatus.INACTIVE);
        return restaurantMapper.toResponse(restaurantRepo.save(restaurant));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RestaurantResponse> findByHotelBranchAndActive(UUID hotelBranchId, Pageable pageable) {
        if(hotelBranchId != null) {
            branchAccess.requireBranch(hotelBranchId);

            return restaurantRepo.findByHotelBranchIdAndStatus(hotelBranchId, ERecordStatus.ACTIVE, pageable)
                    .map(restaurantMapper::toResponse);
        }else{
            return restaurantRepo.findAll(pageable)
                    .map(restaurantMapper::toResponse);
        }
    }
}

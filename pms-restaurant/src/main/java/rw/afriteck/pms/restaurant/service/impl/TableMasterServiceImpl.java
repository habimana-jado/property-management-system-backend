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
import rw.afriteck.pms.restaurant.dtos.CreateTableMasterRequest;
import rw.afriteck.pms.restaurant.dtos.TableMasterResponse;
import rw.afriteck.pms.restaurant.enums.ETableStatus;
import rw.afriteck.pms.restaurant.mapper.TableMasterMapper;
import rw.afriteck.pms.restaurant.model.Restaurant;
import rw.afriteck.pms.restaurant.model.TableMaster;
import rw.afriteck.pms.restaurant.repository.RestaurantRepo;
import rw.afriteck.pms.restaurant.repository.TableMasterRepo;
import rw.afriteck.pms.restaurant.service.TableMasterService;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TableMasterServiceImpl implements TableMasterService {

    private final TableMasterRepo tableMasterRepo;
    private final RestaurantRepo restaurantRepo;
    private final TableMasterMapper tableMasterMapper;
    private final RestaurantBranchAccess branchAccess;

    @Override
    @Transactional
    public TableMasterResponse register(CreateTableMasterRequest tableMasterRequest) {
        TenantContext.require();

        Restaurant restaurant = restaurantRepo.findById(tableMasterRequest.restaurantId())
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant", tableMasterRequest.restaurantId()));

        branchAccess.require(restaurant);

        TableMaster tableMaster = tableMasterMapper.toEntity(tableMasterRequest);
        tableMaster.setTableStatus(ETableStatus.AVAILABLE);
        tableMaster.setRecordStatus(ERecordStatus.ACTIVE);
        tableMaster.setRestaurant(restaurant);
        TableMaster saved = tableMasterRepo.save(tableMaster);

        return tableMasterMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public TableMasterResponse update(UUID id, CreateTableMasterRequest tableMasterRequest) {
        TableMaster tableMaster = tableMasterRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Table Master", id));

        branchAccess.require(tableMaster);

        Restaurant restaurant = restaurantRepo.findById(tableMasterRequest.restaurantId())
                .orElseThrow(() -> new ResourceNotFoundException("Restaurant", tableMasterRequest.restaurantId()));

        branchAccess.require(restaurant);

        tableMasterMapper.updateEntityFromRequest(tableMasterRequest, tableMaster);

        tableMaster.setRestaurant(restaurant);
        return tableMasterMapper.toResponse(tableMasterRepo.save(tableMaster));
    }

    @Transactional(readOnly = true)
    @Override
    public Page<TableMasterResponse> findByHotelBranchId(UUID hotelBranchId, Pageable pageable) {
        return hotelBranchId != null
                ? tableMasterRepo.findByRestaurantHotelBranchId(hotelBranchId, pageable)
                .map(tableMasterMapper::toResponse)
                : tableMasterRepo.findAll(pageable)
                .map(tableMasterMapper::toResponse);
    }

    @Override
    public TableMasterResponse findOne(UUID tableId) {
        TableMaster tableMaster = tableMasterRepo.findById(tableId)
                .orElseThrow(() -> new ResourceNotFoundException("Table Master", tableId));
        branchAccess.require(tableMaster);

        return tableMasterMapper.toResponse(tableMaster);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TableMasterResponse> findByRestaurantAndActive(UUID restaurantId, Pageable pageable) {
        return tableMasterRepo.findByRestaurantIdAndRecordStatus(restaurantId, ERecordStatus.ACTIVE, pageable)
                .map(tableMasterMapper::toResponse);
    }

    @Override
    @Transactional
    public TableMasterResponse changeStatus(UUID tableId, ETableStatus status) {
        TableMaster tableMaster = tableMasterRepo.findById(tableId)
                .orElseThrow(() -> new ResourceNotFoundException("Table Master", tableId));

        branchAccess.require(tableMaster);

        tableMaster.setTableStatus(status);
        TableMaster saved = tableMasterRepo.save(tableMaster);
        return tableMasterMapper.toResponse(saved);
    }

    @Override
    public TableMasterResponse activate(UUID id) {
        TableMaster tableMaster = tableMasterRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Table Master", id));
        branchAccess.require(tableMaster);

        tableMaster.setRecordStatus(ERecordStatus.ACTIVE);
        TableMaster saved = tableMasterRepo.save(tableMaster);
        return tableMasterMapper.toResponse(saved);
    }

    @Override
    public TableMasterResponse deactivate(UUID id) {
        TableMaster tableMaster = tableMasterRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Table Master", id));
        branchAccess.require(tableMaster);

        if (tableMaster.getTableStatus() != ETableStatus.AVAILABLE) {
            // an occupied or billed table has an open bill; hiding it would strand that bill
            throw new BusinessRuleViolationException("TABLE_IN_USE",
                    "Table " + tableMaster.getTableNumber() + " has an open bill and cannot be deactivated");
        }
        tableMaster.setRecordStatus(ERecordStatus.INACTIVE);
        TableMaster saved = tableMasterRepo.save(tableMaster);
        return tableMasterMapper.toResponse(saved);
    }
}

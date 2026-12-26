package rw.afriteck.pms.restaurant.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.afriteck.pms.common.enums.EPayableType;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.discount.DiscountMath;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.exception.InvalidStateException;
import rw.afriteck.pms.common.exception.ResourceNotFoundException;
import rw.afriteck.pms.common.security.CurrentUserService;
import rw.afriteck.pms.payment.service.impl.PaymentService;
import rw.afriteck.pms.restaurant.dtos.*;
import rw.afriteck.pms.restaurant.enums.EBillStatus;
import rw.afriteck.pms.restaurant.enums.ETableBillItemStatus;
import rw.afriteck.pms.restaurant.enums.ETableStatus;
import rw.afriteck.pms.restaurant.mapper.OrderMapper;
import rw.afriteck.pms.restaurant.mapper.TableBillItemMapper;
import rw.afriteck.pms.restaurant.mapper.TableBillResponseMapper;
import rw.afriteck.pms.restaurant.model.MenuMaster;
import rw.afriteck.pms.restaurant.model.TableBill;
import rw.afriteck.pms.restaurant.model.TableBillItem;
import rw.afriteck.pms.restaurant.model.TableMaster;
import rw.afriteck.pms.restaurant.repository.MenuMasterRepo;
import rw.afriteck.pms.restaurant.repository.TableBillItemRepo;
import rw.afriteck.pms.restaurant.repository.TableBillRepo;
import rw.afriteck.pms.restaurant.repository.TableMasterRepo;
import rw.afriteck.pms.restaurant.service.OrderService;
import rw.afriteck.pms.stock.api.StockApi;
import rw.afriteck.pms.stock.api.command.ConsumeForSaleCommand;
import rw.afriteck.pms.stock.api.command.ReverseConsumptionCommand;
import rw.afriteck.pms.stock.api.command.SaleLine;
import rw.afriteck.pms.stock.api.enums.EMovementSourceType;
import rw.afriteck.pms.stock.api.enums.EOutletType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final TableMasterRepo tableMasterRepo;
    private final TableBillRepo tableBillRepo;
    private final TableBillItemRepo tableBillItemRepo;
    private final MenuMasterRepo menuMasterRepo;
    private final TableBillItemMapper tableBillItemMapper;
    private final BillNumberGeneratorServiceImpl billNumberGeneratorServiceImpl;
    private static final List<EBillStatus> ACTIVE_BILL_STATUSES =
            List.of(EBillStatus.OPEN, EBillStatus.BILL_REQUESTED, EBillStatus.PARTIALLY_PAID);
    private final TableBillResponseMapper tableBillResponseMapper;
    private final OrderMapper orderMapper;
    private final PaymentService paymentService;
    private final StockApi stockApi;
    private final CurrentUserService currentUserService;
    private final RestaurantBranchAccess branchAccess;

    @Override
    @Transactional
    public OrderPlacementResponse placeOrder(UUID tableId, PlaceOrderRequest orderRequest) {

        TableMaster table = tableMasterRepo.findById(tableId)
                .orElseThrow(() -> new ResourceNotFoundException("Table", tableId));

        branchAccess.require(table);
        validateTableCanAcceptOrder(table);

        List<UUID> menuItemIds = orderRequest.orderLineRequests().stream()
                .map(OrderLineRequest::menuItemId)
                .distinct()
                .toList();
        Map<UUID, MenuMaster> menuItems = menuMasterRepo.findAllById(menuItemIds).stream()
                .collect(Collectors.toMap(MenuMaster::getId, Function.identity()));

        if (menuItems.size() != menuItemIds.size()) {
            throw new BusinessRuleViolationException("INVALID ITEM_ID","One or more menu items not found");
        }

        // Check if 1st Table Order then branch to openNewBill else retrieve existing tableBill Object
        TableBill bill = retrieveOrCreateActiveBill(table);

        List<TableBillItem> newItems = orderRequest.orderLineRequests().stream()
                .map(line -> {
                    MenuMaster menuItem = menuItems.get(line.menuItemId());
                    TableBillItem item = new TableBillItem();
                    item.setTableBill(bill);
                    item.setMenuMaster(menuItem);
                    item.setTransactionQuantity(line.transactionQuantity());
                    item.setUnitPriceAtOrderTime(menuItem.getUnitPrice());
                    item.setLineTotal(menuItem.getUnitPrice().multiply(BigDecimal.valueOf(line.transactionQuantity())));
                    return item;
                })
                .toList();
        List<TableBillItem> saved = tableBillItemRepo.saveAll(newItems);

        List<TableBillItem> allItems = tableBillItemRepo.findByTableBillIdAndStatus(bill.getId(), ETableBillItemStatus.ACTIVE);
        recalculateTotalsFromItems(bill, allItems);

        List<SaleLine> stockLines = saved.stream()
                .map(i -> new SaleLine(i.getId(), i.getMenuMaster().getStockItemId(),
                        i.getMenuMaster().getRecipeId(),
                        BigDecimal.valueOf(i.getTransactionQuantity()),
                        i.getMenuMaster().isTrackInventory()))
                .toList();
        stockApi.consumeForSale(new ConsumeForSaleCommand(
                EOutletType.RESTAURANT, table.getRestaurant().getId(), null,
                EMovementSourceType.TABLE_BILL_LINE, bill.getId(), stockLines,
                currentUserService.requireCurrentStaffId()));

        return orderMapper.toPlacementResponse(bill, table, newItems);
    }

    @Override
    @Transactional
    public TableBillResponse voidItem(UUID itemId, VoidItemRequest request) {

        TableBillItem item = tableBillItemRepo.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Item not found",itemId));

        TableBill bill = item.getTableBill();

        branchAccess.require(bill);

        if (bill.getBillStatus() != EBillStatus.OPEN && bill.getBillStatus() != EBillStatus.BILL_REQUESTED) {
            throw new BusinessRuleViolationException(
                    "INVALID_BILL_STATE", "Cannot void an item on a bill that is not active");
        }
        if (item.getStatus() == ETableBillItemStatus.VOIDED) {
            throw new BusinessRuleViolationException("ALREADY_VOIDED", "Item is already voided");
        }

        item.setStatus(ETableBillItemStatus.VOIDED);
        item.setVoidReason(request.reason());
        item.setVoidedAt(Instant.now());
        // managed entity — dirty checking persists this on commit

        List<TableBillItem> activeItems = tableBillItemRepo
                .findByTableBillIdAndStatus(bill.getId(), ETableBillItemStatus.ACTIVE);

        recalculateTotalsFromItems(bill, activeItems);

        if (bill.getBillStatus() == EBillStatus.BILL_REQUESTED) {
            bill.setBillStatus(EBillStatus.OPEN);
        }
        stockApi.reverseConsumption(new ReverseConsumptionCommand(
                EMovementSourceType.TABLE_BILL_LINE, null, item.getId(), request.reason(),
                currentUserService.requireCurrentStaffId()));

        //TODO Do no return TableBillResponse here
        return tableBillResponseMapper.toTableBillResponse(bill, bill.getTableMaster(), activeItems, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    @Override
    @Transactional
    public TableSplitResponse splitTable(UUID sourceTableId, SplitTableRequest request) {

        TableMaster sourceTable = tableMasterRepo.findById(sourceTableId)
                .orElseThrow(() -> new ResourceNotFoundException("Source table not found", sourceTableId));

        TableMaster targetTable = tableMasterRepo.findById(request.targetTableId())
                .orElseThrow(() -> new ResourceNotFoundException("Target table not found", request.targetTableId()));

        branchAccess.require(sourceTable);
        branchAccess.require(targetTable);

        // Rule: same restaurant only
        if (!sourceTable.getRestaurant().getId().equals(targetTable.getRestaurant().getId())) {
            throw new BusinessRuleViolationException("SPLIT BILL to Multiple Restaurant Tables", "Cannot split across different restaurants");
        }

        // Rule: target must be free
        if (targetTable.getTableStatus() != ETableStatus.AVAILABLE) {
            throw new InvalidStateException("Target table is not available");
        }

        // Fetch active source bill — OPEN or BILL_REQUESTED only
        TableBill sourceBill = tableBillRepo
                .findActiveBillByTableId(sourceTableId, List.of(EBillStatus.OPEN, EBillStatus.BILL_REQUESTED))
                .orElseThrow(() -> new ResourceNotFoundException("No active bill for source table", sourceTableId));

        requireNoDiscount(sourceBill);

        // single fetch — every active item currently on the source bill
        List<TableBillItem> allItems = tableBillItemRepo.findByTableBillIdAndStatus(sourceBill.getId(), ETableBillItemStatus.ACTIVE);

        Set<UUID> idsToMove = new HashSet<>(request.itemIdsToMove());
        Map<Boolean, List<TableBillItem>> partitioned = allItems.stream()
                .collect(Collectors.partitioningBy(item -> idsToMove.contains(item.getId())));

        List<TableBillItem> itemsToMove = partitioned.get(true);
        List<TableBillItem> itemsRemaining = partitioned.get(false);

        if (itemsToMove.size() != idsToMove.size()) {
            throw new BusinessRuleViolationException("INVALID ITEM MOVE","One or more items do not belong to this table's bill");
        }
        if (itemsToMove.isEmpty() || itemsRemaining.isEmpty()) {
            throw new BusinessRuleViolationException("INVALID ITEM MOVE","Split must move at least one item and leave at least one behind");
        }

        // Create the new bill for the target table
        TableBill newBill = openNewBill(targetTable);
        newBill.setSplitFromBillId(sourceBill.getId());

        // Reparent the selected items
        for (TableBillItem item : itemsToMove) {
            item.setTableBill(newBill); // managed entity — dirty checking handles the update
        }

        // Recalculate totals on both bills
        recalculateTotalsFromItems(sourceBill, itemsRemaining);
        recalculateTotalsFromItems(newBill, itemsToMove);

        // Revert stale snapshot on source bill if it had been requested
        if (sourceBill.getBillStatus() == EBillStatus.BILL_REQUESTED) {
            sourceBill.setBillStatus(EBillStatus.OPEN);
        }

        BigDecimal sourceBillAmountPaid = paymentService.sumPaidAmount(sourceBill.getId(), EPayableType.TABLE_BILL);
        BigDecimal sourceBillRemaining = sourceBill.getTotalAmount().subtract(sourceBillAmountPaid);

        BigDecimal newBillAmountPaid = paymentService.sumPaidAmount(newBill.getId(), EPayableType.TABLE_BILL);
        BigDecimal newBillRemaining = newBill.getTotalAmount().subtract(newBillAmountPaid);

        return new TableSplitResponse(
                tableBillResponseMapper.toTableBillResponse(sourceBill, sourceTable, itemsRemaining, sourceBillAmountPaid, sourceBillRemaining),
                tableBillResponseMapper.toTableBillResponse(newBill, targetTable, itemsToMove, newBillAmountPaid, newBillRemaining)
        );
    }

    @Override
    @Transactional
    public TableBillResponse mergeTable(UUID destinationTableId, MergeTableRequest request) {

        TableMaster destinationTable = tableMasterRepo.findById(destinationTableId)
                .orElseThrow(() -> new ResourceNotFoundException("Target Table",destinationTableId));

        TableMaster sourceTable = tableMasterRepo.findById(request.sourceTableId())
                .orElseThrow(() -> new ResourceNotFoundException("Source Table",request.sourceTableId()));

        branchAccess.require(destinationTable);
        branchAccess.require(sourceTable);

        if (destinationTable.getId().equals(sourceTable.getId())) {
            throw new BusinessRuleViolationException("TABLE_CONFLICT","Cannot merge a table into itself");
        }
        if (!destinationTable.getRestaurant().getId().equals(sourceTable.getRestaurant().getId())) {
            throw new BusinessRuleViolationException("TABLE_CONFLICT","Cannot merge across different restaurants");
        }

        TableBill destinationBill = tableBillRepo
                .findActiveBillByTableId(destinationTableId, List.of(EBillStatus.OPEN, EBillStatus.BILL_REQUESTED))
                .orElseThrow(() -> new ResourceNotFoundException("Bill",destinationTableId));

        TableBill sourceBill = tableBillRepo
                .findActiveBillByTableId(sourceTable.getId(), List.of(EBillStatus.OPEN, EBillStatus.BILL_REQUESTED))
                .orElseThrow(() -> new ResourceNotFoundException("Bill", sourceTable.getId()));

        requireNoDiscount(sourceBill, destinationBill);

        List<TableBillItem> sourceItems = tableBillItemRepo.findByTableBillIdAndStatus(sourceBill.getId(), ETableBillItemStatus.ACTIVE);
        if (sourceItems.isEmpty()) {
            throw new BusinessRuleViolationException("NO_ITEMS_TO_MOVE", "Source table has no items to merge");
        }

        List<TableBillItem> destinationExistingItems = tableBillItemRepo.findByTableBillIdAndStatus(destinationBill.getId(), ETableBillItemStatus.ACTIVE);

        // reparent all source items onto the destination bill
        for (TableBillItem item : sourceItems) {
            item.setTableBill(destinationBill);
        }

        // recompute destination totals against its full item set (existing + merged)
        List<TableBillItem> destinationItems = new ArrayList<>(destinationExistingItems);

        destinationItems.addAll(sourceItems); // in-memory union, no extra query
        recalculateTotalsFromItems(destinationBill, destinationItems);

        // revert stale snapshot if destination had already been requested
        if (destinationBill.getBillStatus() == EBillStatus.BILL_REQUESTED) {
            destinationBill.setBillStatus(EBillStatus.OPEN);
        }

        // close out the source bill
        sourceBill.setBillStatus(EBillStatus.CANCELLED);
        sourceBill.setMergedIntoBillId(destinationBill.getId());

        // free up the source table
        sourceTable.setTableStatus(ETableStatus.AVAILABLE);

        BigDecimal amountPaid = paymentService.sumPaidAmount(destinationBill.getId(), EPayableType.TABLE_BILL);
        BigDecimal remaining = destinationBill.getTotalAmount().subtract(amountPaid);

        return tableBillResponseMapper.toTableBillResponse(destinationBill, destinationTable, destinationItems, amountPaid, remaining);
    }

    // OCCUPIED or AVAILABLE are both fine to accept orders — one opens a new bill,
    // the other adds to the existing one
    private void validateTableCanAcceptOrder(TableMaster table) {
        //One should not place orders on INACTIVE tables
        if (table.getRecordStatus() == ERecordStatus.INACTIVE) {
            throw new InvalidStateException("Table %s is inactive".formatted(table.getId()));
        }
    }

    TableBill retrieveOrCreateActiveBill(TableMaster table) {

        TableBill bill = tableBillRepo.findActiveBillByTableId(table.getId(), ACTIVE_BILL_STATUSES)
                .orElseGet(() -> openNewBill(table));

        if (bill.getBillStatus() == EBillStatus.BILL_REQUESTED) {
            bill.setBillStatus(EBillStatus.OPEN); // snapshot invalidated: a new item is coming
        }

        if (table.getTableStatus().equals(ETableStatus.BILLED)) {
            table.setTableStatus(ETableStatus.OCCUPIED);
            tableMasterRepo.save(table);
        }

        return bill;
    }

    private TableBill openNewBill(TableMaster table) {
        TableBill bill = new TableBill();
        bill.setTableMaster(table);
        bill.setBillNo(billNumberGeneratorServiceImpl.generateBillNo(table.getRestaurant().getId(), table.getRestaurant().getRestaurantCode()));
        bill.setBillStatus(EBillStatus.OPEN);
        bill.setSubtotal(BigDecimal.ZERO);
        //TODO: Replace with real Tax values and Discount implementation
        bill.setTaxAmount(BigDecimal.ZERO);
        bill.setDiscountAmount(BigDecimal.ZERO);
        bill.setTotalAmount(BigDecimal.ZERO);
        TableBill savedBill = tableBillRepo.save(bill);

        // Flip the table to OCCUPIED — only happens on genuinely NEW bills
        table.setTableStatus(ETableStatus.OCCUPIED);
        tableMasterRepo.save(table);

        return savedBill;
    }

    private void recalculateBillTotals(TableBill bill) {
        applyTotals(bill, tableBillItemRepo.sumLineTotalsByBillId(bill.getId()));
        tableBillRepo.save(bill);
    }

    @Transactional
    public void recalculateTotalsFromItems(TableBill bill, List<TableBillItem> items) {
        BigDecimal subtotal = items.stream()
                .map(TableBillItem::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        applyTotals(bill, subtotal);
        // managed entity: dirty checking persists this on commit
    }

    /**
     * Subtotal, discount and total of a bill. A discount rule (percent or fixed amount) follows the items: a percentage
     * is recomputed on the new subtotal, a fixed amount stays. If the items fall to or below a fixed discount (after
     * voids) the discount no longer applies and is dropped, so a bill can never end up with nothing to pay.
     * Tax is not implemented yet and stays zero.
     */
    private void applyTotals(TableBill bill, BigDecimal subtotal) {
        bill.setSubtotal(subtotal);
        BigDecimal discount = BigDecimal.ZERO.setScale(2);
        if (bill.getDiscountType() != null) {
            if (subtotal.signum() <= 0 || DiscountMath.consumesWholeSubtotal(bill.getDiscountType(), bill.getDiscountValue(), subtotal)) {
                bill.setDiscountType(null);
                bill.setDiscountValue(null);
                bill.setDiscountReason(null);
                bill.setDiscountedByUserId(null);
                bill.setDiscountedAt(null);
            } else {
                discount = DiscountMath.amount(bill.getDiscountType(), bill.getDiscountValue(), subtotal);
            }
        }
        bill.setDiscountAmount(discount);
        bill.setTaxAmount(BigDecimal.ZERO);
        bill.setTotalAmount(subtotal.subtract(discount));
    }

    /** Moving items between bills would leave a discount on the wrong bill: it must be removed first. */
    private static void requireNoDiscount(TableBill... bills) {
        for (TableBill b : bills) {
            if (b.getDiscountType() != null) {
                throw new BusinessRuleViolationException("DISCOUNT_BLOCKS_MOVE",
                        "Remove the discount from bill " + b.getBillNo() + " before splitting or merging tables");
            }
        }
    }

    private BigDecimal calculateDiscount(TableBill bill, BigDecimal subtotal) {
        BigDecimal existingDiscount = bill.getDiscountAmount() != null ? bill.getDiscountAmount() : BigDecimal.ZERO;
        if (existingDiscount.compareTo(subtotal) > 0) {
            throw new BusinessRuleViolationException("INVALID DISCOUNT","Discount cannot exceed subtotal");
        }
        return existingDiscount;
    }

    private BigDecimal calculateTax(TableBill bill, BigDecimal taxableAmount) {
        BigDecimal taxRate = bill.getTableMaster().getRestaurant().getTaxRate(); // e.g., 0.18 for 18%
        return taxableAmount.multiply(taxRate);
    }
}

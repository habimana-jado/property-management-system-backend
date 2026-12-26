package rw.afriteck.pms.restaurant.service.impl;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import rw.afriteck.pms.property.model.HotelBranch;
import rw.afriteck.pms.restaurant.model.Restaurant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.afriteck.pms.common.discount.ApplyDiscountRequest;
import rw.afriteck.pms.common.discount.DiscountInfo;
import rw.afriteck.pms.common.discount.DiscountMath;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.exception.ResourceNotFoundException;
import rw.afriteck.pms.common.security.CurrentUserService;
import rw.afriteck.pms.credit.dtos.GrantCreditRequest;
import rw.afriteck.pms.credit.service.CreditService;
import rw.afriteck.pms.payment.dtos.PaymentResult;
import rw.afriteck.pms.payment.dtos.ProcessPaymentRequest;
import rw.afriteck.pms.common.enums.EPayableType;
import rw.afriteck.pms.restaurant.dtos.*;
import rw.afriteck.pms.payment.mapper.PaymentMapper;
import rw.afriteck.pms.payment.service.impl.PaymentService;
import rw.afriteck.pms.restaurant.enums.EBillStatus;
import rw.afriteck.pms.restaurant.enums.ETableBillItemStatus;
import rw.afriteck.pms.restaurant.enums.ETableStatus;
import rw.afriteck.pms.restaurant.mapper.BillSnapshotMapper;
import rw.afriteck.pms.restaurant.mapper.TableBillResponseMapper;
import rw.afriteck.pms.restaurant.model.TableBill;
import rw.afriteck.pms.restaurant.model.TableBillItem;
import rw.afriteck.pms.restaurant.model.TableMaster;
import rw.afriteck.pms.restaurant.repository.TableBillItemRepo;
import rw.afriteck.pms.restaurant.repository.TableBillRepo;
import rw.afriteck.pms.restaurant.repository.TableMasterRepo;
import rw.afriteck.pms.restaurant.service.TableBillService;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TableBillServiceImpl implements TableBillService {
    private final TableMasterRepo tableMasterRepo;
    private final TableBillItemRepo tableBillItemRepo;
    private final TableBillRepo tableBillRepo;
    private final TableBillResponseMapper tableBillResponseMapper;
    private final BillSnapshotMapper billSnapshotMapper;
    private final PaymentMapper paymentMapper;
    private final PaymentService paymentService;
    private final CreditService creditService;
    private final RestaurantBranchAccess branchAccess;
    private final CurrentUserService currentUserService;

    @Override
    @Transactional
    public TableBillResponse requestBill(UUID tableId) {

        TableMaster tableMaster = tableMasterRepo.findById(tableId)
                .orElseThrow(() -> new ResourceNotFoundException("Table Master", tableId));

        branchAccess.require(tableMaster);

        Optional<TableBill> activeBill = tableBillRepo.findActiveBillByTableId(tableId, List.of(EBillStatus.OPEN, EBillStatus.BILL_REQUESTED, EBillStatus.PARTIALLY_PAID));

        if (activeBill.isEmpty()) {
            return TableBillResponse.empty(tableMaster.getTableNumber());
        }

        TableBill bill = activeBill.get();
        List<TableBillItem> items = tableBillItemRepo.findByTableBillIdAndStatus(bill.getId(), ETableBillItemStatus.ACTIVE);

        BigDecimal amountPaid = paymentService.sumPaidAmount(bill.getId(), EPayableType.TABLE_BILL); // call into pms-payment
        BigDecimal remaining = bill.getTotalAmount().subtract(amountPaid);

        return tableBillResponseMapper.toTableBillResponse(bill, tableMaster, items, amountPaid, remaining);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> findActiveBillId(UUID tableId) {
        TableMaster tableMaster = tableMasterRepo.findById(tableId)
                .orElseThrow(() -> new ResourceNotFoundException("Table Master", tableId));
        branchAccess.require(tableMaster);
        return tableBillRepo
                .findActiveBillByTableId(tableId, List.of(EBillStatus.OPEN, EBillStatus.BILL_REQUESTED, EBillStatus.PARTIALLY_PAID))
                .map(TableBill::getId);
    }

    @Override
    @Transactional
    public BillSnapshotResponse requestBillItemsCombined(UUID tableId) {
        TableBill tableBill = tableBillRepo.findActiveBillByTableId(
                tableId,
                List.of(EBillStatus.OPEN, EBillStatus.BILL_REQUESTED)
        ).orElseThrow(() -> new ResourceNotFoundException("No active bill for this table", tableId));

        TableMaster tableMaster = tableMasterRepo.findById(tableId)
                .orElseThrow(() -> new ResourceNotFoundException("Table Master", tableId));

        branchAccess.require(tableMaster);

        List<TableBillItem> tableBillItems = tableBillItemRepo.findByTableBillIdAndStatus(tableBill.getId(), ETableBillItemStatus.ACTIVE);
        if (tableBillItems.isEmpty()) {
            throw new BusinessRuleViolationException("EMPTY_BILL_REQUEST", "Bill Requested cannot be empty Bill");
        }

        tableBill.setBillStatus(EBillStatus.BILL_REQUESTED);
        tableBillRepo.save(tableBill);

        tableMaster.setTableStatus(ETableStatus.BILLED);
        tableMasterRepo.save(tableMaster);

        List<CombinedBillLineResponse> itemsCombined = combineForBillSnapshot(tableBillItems);

        return billSnapshotMapper.toBillSnapshotResponse(tableBill, tableMaster, itemsCombined);
    }

    @Override
    @Transactional
    public TableBillResponse recordPayment(UUID tableBillId, RecordPaymentRequest request) {

        TableBill bill = tableBillRepo.findByIdForUpdate(tableBillId)
                .orElseThrow(() -> new ResourceNotFoundException("Bill", tableBillId));

        branchAccess.require(bill);

        if (bill.getBillStatus() == EBillStatus.PAID || bill.getBillStatus() == EBillStatus.CANCELLED) {
            throw new BusinessRuleViolationException("INVALID_BILL_STATE", "Bill is already settled or cancelled");
        }

        //TODO Accept different payment methods at once say CASH + CARD
        PaymentResult result = paymentService.processPayment(new ProcessPaymentRequest(
                bill.getId(),
                EPayableType.TABLE_BILL,
                bill.getTotalAmount(),
                request.amount(),
                request.method(),
                request.reference()
        ));

        bill.setBillStatus(result.fullySettled() ? EBillStatus.PAID : EBillStatus.PARTIALLY_PAID);

        if (result.fullySettled()) {
            bill.getTableMaster().setTableStatus(ETableStatus.AVAILABLE);
        }

        List<TableBillItem> items = tableBillItemRepo
                .findByTableBillIdAndStatus(bill.getId(), ETableBillItemStatus.ACTIVE);

        return tableBillResponseMapper.toTableBillResponse(bill, bill.getTableMaster(), items, request.amount(), result.remainingBalance());
    }

    @Override
    @Transactional
    public TableBillResponse compBill(UUID tableBillId, CompBillRequest request) {

        TableBill bill = tableBillRepo.findById(tableBillId)
                .orElseThrow(() -> new ResourceNotFoundException("Bill not found", tableBillId));

        branchAccess.require(bill);

        if (bill.getBillStatus() != EBillStatus.OPEN && bill.getBillStatus() != EBillStatus.BILL_REQUESTED) {
            throw new BusinessRuleViolationException(
                    "INVALID_BILL_STATE", "Only an active, unpaid bill can be comped");
        }

        List<TableBillItem> activeItems = tableBillItemRepo
                .findByTableBillIdAndStatus(bill.getId(), ETableBillItemStatus.ACTIVE);

        if (activeItems.isEmpty()) {
            throw new BusinessRuleViolationException("EMPTY_BILL", "Cannot comp a bill with no items");
        }

        bill.setBillStatus(EBillStatus.COMPED);
        bill.setCompReason(request.reason());
        bill.setCompAuthorizedBy(request.authorizedBy());
        bill.setCompedAt(Instant.now());
        // managed entity — dirty checking persists this on commit

        bill.getTableMaster().setTableStatus(ETableStatus.AVAILABLE);

        return tableBillResponseMapper.toTableBillResponse(bill, bill.getTableMaster(), activeItems, BigDecimal.ZERO, bill.getTotalAmount());
    }

    @Override
    @Transactional
    public DiscountInfo applyDiscount(UUID tableBillId, ApplyDiscountRequest request) {
        TableBill bill = tableBillRepo.findByIdForUpdate(tableBillId)
                .orElseThrow(() -> new ResourceNotFoundException("Bill", tableBillId));
        branchAccess.require(bill);
        requireDiscountable(bill);
        DiscountMath.validate(request, bill.getSubtotal());

        BigDecimal amount = DiscountMath.amount(request.type(), request.value(), bill.getSubtotal());
        bill.setDiscountType(request.type());
        bill.setDiscountValue(request.value());
        bill.setDiscountReason(request.reason().trim());
        bill.setDiscountedByUserId(currentUserService.requireCurrentUserId());
        bill.setDiscountedAt(Instant.now());
        bill.setDiscountAmount(amount);
        bill.setTotalAmount(bill.getSubtotal().add(bill.getTaxAmount()).subtract(amount));
        return info(bill);
    }

    @Override
    @Transactional
    public DiscountInfo removeDiscount(UUID tableBillId) {
        TableBill bill = tableBillRepo.findByIdForUpdate(tableBillId)
                .orElseThrow(() -> new ResourceNotFoundException("Bill", tableBillId));
        branchAccess.require(bill);
        requireDiscountable(bill);

        bill.setDiscountType(null);
        bill.setDiscountValue(null);
        bill.setDiscountReason(null);
        bill.setDiscountedByUserId(null);
        bill.setDiscountedAt(null);
        bill.setDiscountAmount(BigDecimal.ZERO.setScale(2));
        bill.setTotalAmount(bill.getSubtotal().add(bill.getTaxAmount()));
        return info(bill);
    }

    @Override
    @Transactional(readOnly = true)
    public DiscountInfo discountOf(UUID tableBillId) {
        TableBill bill = tableBillRepo.findById(tableBillId)
                .orElseThrow(() -> new ResourceNotFoundException("Bill", tableBillId));
        branchAccess.require(bill);
        return info(bill);
    }

    /** A discount changes what is owed, so it is only allowed while nothing has been received. */
    private void requireDiscountable(TableBill bill) {
        if (bill.getBillStatus() != EBillStatus.OPEN && bill.getBillStatus() != EBillStatus.BILL_REQUESTED) {
            throw new BusinessRuleViolationException("INVALID_BILL_STATE", "Only an active, unpaid bill can be discounted");
        }
        if (paymentService.sumPaidAmount(bill.getId(), EPayableType.TABLE_BILL).signum() > 0) {
            throw new BusinessRuleViolationException("DISCOUNT_AFTER_PAYMENT",
                    "This bill already has a payment, so its discount can no longer be changed");
        }
    }

    private static DiscountInfo info(TableBill bill) {
        if (bill.getDiscountType() == null) {
            return DiscountInfo.none();
        }
        return new DiscountInfo(bill.getDiscountType(), bill.getDiscountValue(), bill.getDiscountAmount(),
                bill.getDiscountReason(), bill.getDiscountedByUserId(), bill.getDiscountedAt());
    }

    @Transactional
    @Override
    public TableBillResponse closeBillOnCredit(UUID tableBillId, CloseOnCreditRequest request) {

        TableBill bill = tableBillRepo.findByIdForUpdate(tableBillId)
                .orElseThrow(() -> new ResourceNotFoundException("Bill", tableBillId));

        branchAccess.require(bill);

        if (!List.of(EBillStatus.OPEN, EBillStatus.BILL_REQUESTED, EBillStatus.PARTIALLY_PAID)
                .contains(bill.getBillStatus())) {
            throw new BusinessRuleViolationException("INVALID_BILL_STATE", "Bill cannot be closed on credit");
        }

        BigDecimal alreadyPaid = paymentService.sumPaidAmount(bill.getId(), EPayableType.TABLE_BILL);
        BigDecimal remaining = bill.getTotalAmount().subtract(alreadyPaid);

        if (remaining.signum() <= 0) {
            throw new BusinessRuleViolationException("NOTHING_TO_CREDIT", "Bill has no remaining balance");
        }

        creditService.grantCredit(new GrantCreditRequest(
                bill.getTableMaster().getRestaurant().getHotelBranch().getId(),
                request.customerId(),
                EPayableType.TABLE_BILL,
                bill.getId(),
                bill.getBillNo(),
                remaining,               // only the unpaid remainder goes on credit
                request.dueDate()
        ));

        bill.setBillStatus(EBillStatus.ON_CREDIT);
        bill.getTableMaster().setTableStatus(ETableStatus.AVAILABLE);

        List<TableBillItem> items = tableBillItemRepo
                .findByTableBillIdAndStatus(bill.getId(), ETableBillItemStatus.ACTIVE);

        return tableBillResponseMapper.toTableBillResponse(bill, bill.getTableMaster(), items, BigDecimal.ZERO, bill.getTotalAmount());
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BillSummaryResponse> searchBills(BillSearchCriteria criteria, Pageable pageable) {
        Optional<UUID> restricted = branchAccess.restrictedBranchId();
        String text = criteria.billNo() == null ? null : criteria.billNo().trim().toLowerCase();

        Specification<TableBill> spec = (root, query, cb) -> {
            Join<TableBill, TableMaster> table = root.join("tableMaster");
            Join<TableMaster, Restaurant> restaurant = table.join("restaurant");
            Join<Restaurant, HotelBranch> branch = restaurant.join("hotelBranch");
            List<Predicate> where = new ArrayList<>();
            if (restricted.isPresent()) {
                where.add(cb.equal(branch.get("id"), restricted.get()));        // the token decides, never the request
            } else if (criteria.branchId() != null) {
                where.add(cb.equal(branch.get("id"), criteria.branchId()));
            }
            if (criteria.restaurantId() != null) where.add(cb.equal(restaurant.get("id"), criteria.restaurantId()));
            if (criteria.status() != null) where.add(cb.equal(root.get("billStatus"), criteria.status()));
            if (criteria.from() != null) where.add(cb.greaterThanOrEqualTo(root.get("createdAt"), criteria.from()));
            if (criteria.to() != null) where.add(cb.lessThan(root.get("createdAt"), criteria.to()));
            if (text != null && !text.isEmpty()) {
                where.add(cb.like(cb.lower(root.get("billNo")), "%" + text.replace("%", "").replace("_", "") + "%"));
            }
            return cb.and(where.toArray(new Predicate[0]));
        };

        Pageable newestFirst = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.DESC, "createdAt"));
        return tableBillRepo.findAll(spec, newestFirst).map(bill -> new BillSummaryResponse(
                bill.getId(), bill.getBillNo(), bill.getBillStatus(),
                bill.getTableMaster().getRestaurant().getRestaurantName(), bill.getTableMaster().getTableNumber(),
                bill.getTotalAmount(), paymentService.sumPaidAmount(bill.getId(), EPayableType.TABLE_BILL), bill.getCreatedAt()));
    }

    @Override
    @Transactional(readOnly = true)
    public BillDetailResponse getBillDetail(UUID tableBillId) {
        TableBill bill = tableBillRepo.findById(tableBillId)
                .orElseThrow(() -> new ResourceNotFoundException("Bill", tableBillId));
        branchAccess.require(bill);

        TableMaster table = bill.getTableMaster();
        BigDecimal paid = paymentService.sumPaidAmount(bill.getId(), EPayableType.TABLE_BILL);
        boolean open = bill.getBillStatus() == EBillStatus.OPEN || bill.getBillStatus() == EBillStatus.BILL_REQUESTED
                || bill.getBillStatus() == EBillStatus.PARTIALLY_PAID;
        BigDecimal remaining = open ? bill.getTotalAmount().subtract(paid).max(BigDecimal.ZERO) : BigDecimal.ZERO;

        List<BillItemRecord> items = tableBillItemRepo.findByTableBillIdOrderByCreatedAtAsc(bill.getId()).stream()
                .map(i -> new BillItemRecord(i.getId(), i.getMenuMaster() == null ? "-" : i.getMenuMaster().getMenuItemName(),
                        i.getTransactionQuantity(), i.getUnitPriceAtOrderTime(), i.getLineTotal(), i.getRemarks(),
                        i.getStatus() == ETableBillItemStatus.VOIDED, i.getVoidReason(), i.getVoidedAt()))
                .toList();

        return new BillDetailResponse(bill.getId(), bill.getBillNo(), bill.getBillStatus(),
                table.getRestaurant().getRestaurantName(), table.getId(), table.getTableNumber(), bill.getCreatedAt(),
                bill.getSubtotal(), bill.getTaxAmount(), bill.getDiscountAmount(), bill.getTotalAmount(), paid, remaining,
                bill.getCompReason(), bill.getCompAuthorizedBy(), bill.getCompedAt(),
                billNoOf(bill.getMergedIntoBillId()), billNoOf(bill.getSplitFromBillId()),
                items, paymentService.listPayments(bill.getId(), EPayableType.TABLE_BILL));
    }

    private String billNoOf(UUID billId) {
        return billId == null ? null : tableBillRepo.findById(billId).map(TableBill::getBillNo).orElse(null);
    }

    public List<CombinedBillLineResponse> combineForBillSnapshot(List<TableBillItem> items) {
        record GroupKey(UUID menuItemId, BigDecimal unitPrice) {
        }

        Map<GroupKey, List<TableBillItem>> grouped = items.stream()
                .collect(Collectors.groupingBy(
                        i -> new GroupKey(i.getMenuMaster().getId(), i.getUnitPriceAtOrderTime()),
                        LinkedHashMap::new,   // preserves first-seen order — reads naturally on a printed bill
                        Collectors.toList()
                ));

        return grouped.values().stream()
                .map(group -> {
                    TableBillItem sample = group.getFirst();
                    int totalQty = group.stream().mapToInt(TableBillItem::getTransactionQuantity).sum();
                    BigDecimal totalLine = group.stream()
                            .map(TableBillItem::getLineTotal)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);

                    return new CombinedBillLineResponse(
                            sample.getMenuMaster().getMenuItemName(),
                            totalQty,
                            sample.getUnitPriceAtOrderTime(),
                            totalLine
                    );
                })
                .toList();
    }
}

package rw.afriteck.pms.expense.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.security.BranchAccessGuard;
import rw.afriteck.pms.expense.dtos.CategoryTotal;
import rw.afriteck.pms.expense.dtos.ExpenseSummaryResponse;
import rw.afriteck.pms.expense.dtos.PayablesAgingResponse;
import rw.afriteck.pms.expense.dtos.PayablesBuckets;
import rw.afriteck.pms.expense.dtos.VendorPayablesRow;
import rw.afriteck.pms.expense.enums.EExpenseKind;
import rw.afriteck.pms.expense.enums.EPayablesBucket;
import rw.afriteck.pms.expense.enums.EVendorBillStatus;
import rw.afriteck.pms.expense.model.ExpenseCategory;
import rw.afriteck.pms.expense.model.Vendor;
import rw.afriteck.pms.expense.model.VendorBill;
import rw.afriteck.pms.expense.model.VendorBillLine;
import rw.afriteck.pms.expense.repository.VendorBillRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ExpenseReportService {

    private static final List<EVendorBillStatus> OPEN =
            List.of(EVendorBillStatus.UNPAID, EVendorBillStatus.PARTIALLY_PAID);

    private final VendorBillRepository billRepo;
    private final BranchAccessGuard branchGuard;

    /** What the hotel owes each vendor, by how overdue it is. asOf is a parameter so the buckets can be tested with fixed dates. */
    @Transactional(readOnly = true)
    public PayablesAgingResponse payablesAging(LocalDate asOf) {
        Optional<UUID> restricted = branchGuard.restrictedBranchId();

        Map<UUID, Vendor> vendors = new HashMap<>();
        Map<UUID, Map<EPayablesBucket, BigDecimal>> perVendor = new HashMap<>();
        Map<EPayablesBucket, BigDecimal> grand = emptyBuckets();

        for (VendorBill bill : billRepo.findOpenWithVendor(OPEN)) {
            if (restricted.isPresent() && !restricted.get().equals(bill.getBranchId())) {
                continue;
            }
            EPayablesBucket bucket = EPayablesBucket.of(bill.getDueDate(), asOf);
            BigDecimal owed = bill.balance();
            vendors.putIfAbsent(bill.getVendor().getId(), bill.getVendor());
            perVendor.computeIfAbsent(bill.getVendor().getId(), id -> emptyBuckets()).merge(bucket, owed, BigDecimal::add);
            grand.merge(bucket, owed, BigDecimal::add);
        }

        List<VendorPayablesRow> rows = perVendor.entrySet().stream()
                .map(e -> new VendorPayablesRow(e.getKey(), vendors.get(e.getKey()).getName(), PayablesBuckets.from(e.getValue())))
                .sorted(Comparator.comparing((VendorPayablesRow row) -> row.totals().total()).reversed())
                .toList();
        return new PayablesAgingResponse(asOf, rows, PayablesBuckets.from(grand));
    }

    /** Costs incurred in a period, by category (bill date, paid or not, cancelled bills excluded). */
    @Transactional(readOnly = true)
    public ExpenseSummaryResponse summary(LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from)) {
            throw new BusinessRuleViolationException("INVALID_PERIOD", "Give a start date and an end date that is not before it");
        }
        Optional<UUID> restricted = branchGuard.restrictedBranchId();

        Map<UUID, BigDecimal> totals = new LinkedHashMap<>();
        Map<UUID, ExpenseCategory> categories = new HashMap<>();
        Map<UUID, VendorBill> bills = new HashMap<>();

        for (VendorBillLine line : billRepo.findLinesInRange(EVendorBillStatus.CANCELLED, from, to)) {
            VendorBill bill = line.getBill();
            if (restricted.isPresent() && !restricted.get().equals(bill.getBranchId())) {
                continue;
            }
            ExpenseCategory category = line.getCategory();
            categories.putIfAbsent(category.getId(), category);
            totals.merge(category.getId(), line.getLineTotal(), BigDecimal::add);
            bills.putIfAbsent(bill.getId(), bill);
        }

        List<CategoryTotal> byCategory = totals.entrySet().stream()
                .map(e -> {
                    ExpenseCategory c = categories.get(e.getKey());
                    return new CategoryTotal(c.getId(), c.getName(), c.getKind(), e.getValue());
                })
                .sorted(Comparator.comparing(CategoryTotal::total).reversed())
                .toList();

        BigDecimal costOfGoods = sumOf(byCategory, EExpenseKind.COST_OF_GOODS);
        BigDecimal operating = sumOf(byCategory, EExpenseKind.OPERATING);
        BigDecimal tax = bills.values().stream().map(VendorBill::getTaxAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new ExpenseSummaryResponse(from, to, byCategory, costOfGoods, operating, tax,
                costOfGoods.add(operating).add(tax));
    }

    private static BigDecimal sumOf(List<CategoryTotal> totals, EExpenseKind kind) {
        return totals.stream().filter(t -> t.kind() == kind).map(CategoryTotal::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static Map<EPayablesBucket, BigDecimal> emptyBuckets() {
        Map<EPayablesBucket, BigDecimal> buckets = new EnumMap<>(EPayablesBucket.class);
        for (EPayablesBucket bucket : EPayablesBucket.values()) {
            buckets.put(bucket, BigDecimal.ZERO);
        }
        return buckets;
    }
}

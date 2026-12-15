package rw.afriteck.pms.expense.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.security.BranchAccessGuard;
import rw.afriteck.pms.expense.dtos.CategoryTotal;
import rw.afriteck.pms.expense.dtos.ExpenseSummaryResponse;
import rw.afriteck.pms.expense.dtos.PayablesAgingResponse;
import rw.afriteck.pms.expense.enums.EExpenseKind;
import rw.afriteck.pms.expense.enums.EVendorBillStatus;
import rw.afriteck.pms.expense.model.ExpenseCategory;
import rw.afriteck.pms.expense.model.Vendor;
import rw.afriteck.pms.expense.model.VendorBill;
import rw.afriteck.pms.expense.model.VendorBillLine;
import rw.afriteck.pms.expense.repository.VendorBillRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExpenseReportServiceTest {

    private static final LocalDate AS_OF = LocalDate.of(2026, 11, 25);

    @Mock VendorBillRepository billRepo;
    @Mock BranchAccessGuard branchGuard;
    @InjectMocks ExpenseReportService service;

    private Vendor vendor(String name) {
        Vendor v = new Vendor();
        v.setId(UUID.randomUUID());
        v.setName(name);
        return v;
    }

    private VendorBill openBill(Vendor vendor, UUID branchId, String total, String paid, LocalDate dueDate) {
        VendorBill b = new VendorBill();
        b.setId(UUID.randomUUID());
        b.setVendor(vendor);
        b.setBranchId(branchId);
        b.setDueDate(dueDate);
        b.setTotalAmount(new BigDecimal(total));
        b.setAmountPaid(new BigDecimal(paid));
        b.setStatus(new BigDecimal(paid).signum() == 0 ? EVendorBillStatus.UNPAID : EVendorBillStatus.PARTIALLY_PAID);
        return b;
    }

    private ExpenseCategory category(String name, EExpenseKind kind) {
        ExpenseCategory c = new ExpenseCategory();
        c.setId(UUID.randomUUID());
        c.setName(name);
        c.setKind(kind);
        return c;
    }

    private VendorBillLine line(VendorBill bill, ExpenseCategory category, String total) {
        VendorBillLine l = new VendorBillLine();
        l.setId(UUID.randomUUID());
        l.setBill(bill);
        l.setCategory(category);
        l.setLineTotal(new BigDecimal(total));
        return l;
    }

    // ---------------------------------------------------------------- payables

    @Test
    void payablesAreGroupedByVendorAndBucketAndTheBiggestDebtComesFirst() {
        Vendor farms = vendor("Fresh Farms");
        Vendor power = vendor("Power Co");
        when(billRepo.findOpenWithVendor(anyList())).thenReturn(List.of(
                openBill(farms, null, "10000", "0", AS_OF.plusDays(10)),        // not yet due
                openBill(farms, null, "20000", "5000", AS_OF.minusDays(45)),    // 15,000 still owed, 31-60 days late
                openBill(power, null, "30000", "0", AS_OF.minusDays(100))));    // over 90 days late

        PayablesAgingResponse report = service.payablesAging(AS_OF);

        assertThat(report.vendors()).hasSize(2);
        assertThat(report.vendors().get(0).vendorName()).isEqualTo("Power Co");
        assertThat(report.vendors().get(0).totals().over90()).isEqualByComparingTo("30000");

        assertThat(report.vendors().get(1).vendorName()).isEqualTo("Fresh Farms");
        assertThat(report.vendors().get(1).totals().current()).isEqualByComparingTo("10000");
        assertThat(report.vendors().get(1).totals().days31To60()).isEqualByComparingTo("15000");   // the balance, not the total
        assertThat(report.vendors().get(1).totals().total()).isEqualByComparingTo("25000");

        assertThat(report.grandTotals().total()).isEqualByComparingTo("55000");
    }

    @Test
    void aBranchUserSeesOnlyTheirOwnBranchsDebts() {
        UUID mine = UUID.randomUUID();
        Vendor farms = vendor("Fresh Farms");
        when(branchGuard.restrictedBranchId()).thenReturn(Optional.of(mine));
        when(billRepo.findOpenWithVendor(anyList())).thenReturn(List.of(
                openBill(farms, mine, "10000", "0", AS_OF),
                openBill(farms, UUID.randomUUID(), "99999", "0", AS_OF),   // another branch
                openBill(farms, null, "88888", "0", AS_OF)));              // hotel-wide: not theirs to see

        PayablesAgingResponse report = service.payablesAging(AS_OF);

        assertThat(report.grandTotals().total()).isEqualByComparingTo("10000");
    }

    @Test
    void nothingOwedGivesZeroedTotals() {
        when(billRepo.findOpenWithVendor(anyList())).thenReturn(List.of());

        PayablesAgingResponse report = service.payablesAging(AS_OF);

        assertThat(report.vendors()).isEmpty();
        assertThat(report.grandTotals().total()).isEqualByComparingTo("0");
    }

    // ---------------------------------------------------------------- summary

    @Test
    void theSummarySplitsCostOfGoodsFromOperatingCostsAndCountsTaxOncePerBill() {
        LocalDate from = LocalDate.of(2026, 11, 1);
        LocalDate to = LocalDate.of(2026, 11, 30);
        ExpenseCategory chickens = category("Stock purchases", EExpenseKind.COST_OF_GOODS);
        ExpenseCategory freight = category("Transport and delivery", EExpenseKind.COST_OF_GOODS);
        ExpenseCategory electricity = category("Electricity", EExpenseKind.OPERATING);

        VendorBill delivery = openBill(vendor("Fresh Farms"), null, "55500", "0", null);
        delivery.setTaxAmount(new BigDecimal("500"));
        VendorBill power = openBill(vendor("Power Co"), null, "12000", "0", null);
        power.setTaxAmount(BigDecimal.ZERO);

        when(billRepo.findLinesInRange(eq(EVendorBillStatus.CANCELLED), eq(from), eq(to))).thenReturn(List.of(
                line(delivery, chickens, "50000"),
                line(delivery, freight, "5000"),
                line(power, electricity, "12000")));

        ExpenseSummaryResponse summary = service.summary(from, to);

        assertThat(summary.byCategory()).extracting(CategoryTotal::categoryName)
                .containsExactly("Stock purchases", "Electricity", "Transport and delivery");   // biggest first
        assertThat(summary.costOfGoods()).isEqualByComparingTo("55000");
        assertThat(summary.operating()).isEqualByComparingTo("12000");
        assertThat(summary.tax()).isEqualByComparingTo("500");      // two lines of one bill, counted once
        assertThat(summary.grandTotal()).isEqualByComparingTo("67500");
    }

    @Test
    void aBranchUserSummaryLeavesOutOtherBranches() {
        UUID mine = UUID.randomUUID();
        LocalDate from = LocalDate.of(2026, 11, 1);
        LocalDate to = LocalDate.of(2026, 11, 30);
        ExpenseCategory rent = category("Rent", EExpenseKind.OPERATING);
        VendorBill ours = openBill(vendor("Landlord"), mine, "1000", "0", null);
        VendorBill theirs = openBill(vendor("Landlord"), UUID.randomUUID(), "9000", "0", null);

        when(branchGuard.restrictedBranchId()).thenReturn(Optional.of(mine));
        when(billRepo.findLinesInRange(eq(EVendorBillStatus.CANCELLED), eq(from), eq(to))).thenReturn(List.of(
                line(ours, rent, "1000"), line(theirs, rent, "9000")));

        assertThat(service.summary(from, to).operating()).isEqualByComparingTo("1000");
    }

    @Test
    void aPeriodThatEndsBeforeItStartsIsRefused() {
        assertThatThrownBy(() -> service.summary(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 11, 1)))
                .isInstanceOf(BusinessRuleViolationException.class);
    }
}

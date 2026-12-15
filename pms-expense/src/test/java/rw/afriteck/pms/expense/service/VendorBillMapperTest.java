package rw.afriteck.pms.expense.service;

import org.junit.jupiter.api.Test;
import rw.afriteck.pms.common.enums.EPaymentMethod;
import rw.afriteck.pms.expense.dtos.VendorBillLineResponse;
import rw.afriteck.pms.expense.dtos.VendorBillResponse;
import rw.afriteck.pms.expense.dtos.VendorBillSummaryResponse;
import rw.afriteck.pms.expense.enums.EExpenseKind;
import rw.afriteck.pms.expense.enums.EVendorBillStatus;
import rw.afriteck.pms.expense.enums.EVendorPaymentStatus;
import rw.afriteck.pms.expense.model.ExpenseCategory;
import rw.afriteck.pms.expense.model.Vendor;
import rw.afriteck.pms.expense.model.VendorBill;
import rw.afriteck.pms.expense.model.VendorBillLine;
import rw.afriteck.pms.expense.model.VendorPayment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class VendorBillMapperTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 25);

    private final VendorBillMapper mapper = new VendorBillMapper();

    private VendorBill bill(EVendorBillStatus status, String paid, LocalDate dueDate) {
        Vendor vendor = new Vendor();
        vendor.setId(UUID.randomUUID());
        vendor.setName("Fresh Farms");

        ExpenseCategory goods = new ExpenseCategory();
        goods.setId(UUID.randomUUID());
        goods.setName("Stock purchases");
        goods.setKind(EExpenseKind.COST_OF_GOODS);
        ExpenseCategory freight = new ExpenseCategory();
        freight.setId(UUID.randomUUID());
        freight.setName("Transport and delivery");
        freight.setKind(EExpenseKind.COST_OF_GOODS);

        VendorBill bill = new VendorBill();
        bill.setId(UUID.randomUUID());
        bill.setVendor(vendor);
        bill.setBranchId(UUID.randomUUID());
        bill.setVendorInvoiceNo("INV-2041");
        bill.setBillDate(TODAY.minusDays(20));
        bill.setDueDate(dueDate);
        bill.setStatus(status);
        bill.setSubtotal(new BigDecimal("55000"));
        bill.setTotalAmount(new BigDecimal("55000"));
        bill.setAmountPaid(new BigDecimal(paid));
        bill.addLine(line(1, "Chickens", goods, "20", "2500", "50000"));
        bill.addLine(line(2, "Transport", freight, "1", "5000", "5000"));
        return bill;
    }

    private VendorBillLine line(int no, String description, ExpenseCategory category, String qty, String price, String total) {
        VendorBillLine l = new VendorBillLine();
        l.setId(UUID.randomUUID());
        l.setLineNo(no);
        l.setDescription(description);
        l.setCategory(category);
        l.setQuantity(new BigDecimal(qty));
        l.setUnitPrice(new BigDecimal(price));
        l.setLineTotal(new BigDecimal(total));
        return l;
    }

    private VendorPayment payment(String amount, EVendorPaymentStatus status, String voidReason) {
        VendorPayment p = new VendorPayment();
        p.setId(UUID.randomUUID());
        p.setAmount(new BigDecimal(amount));
        p.setMethod(EPaymentMethod.MOBILE_MONEY);
        p.setPaidOn(TODAY);
        p.setReference("MM-77");
        p.setStatus(status);
        p.setVoidReason(voidReason);
        return p;
    }

    @Test
    void theResponseCarriesTheBillItsLinesAndItsPayments() {
        VendorBill bill = bill(EVendorBillStatus.PARTIALLY_PAID, "20000", TODAY.plusDays(5));

        VendorBillResponse response = mapper.toResponse(bill, List.of(
                payment("20000", EVendorPaymentStatus.COMPLETED, null),
                payment("5000", EVendorPaymentStatus.VOIDED, "wrong bill")), TODAY);

        assertThat(response.vendorName()).isEqualTo("Fresh Farms");
        assertThat(response.vendorInvoiceNo()).isEqualTo("INV-2041");
        assertThat(response.totalAmount()).isEqualByComparingTo("55000");
        assertThat(response.amountPaid()).isEqualByComparingTo("20000");
        assertThat(response.balance()).isEqualByComparingTo("35000");

        assertThat(response.lines()).extracting(
                        VendorBillLineResponse::lineNo, VendorBillLineResponse::description, VendorBillLineResponse::categoryName)
                .containsExactly(
                        tuple(1, "Chickens", "Stock purchases"),
                        tuple(2, "Transport", "Transport and delivery"));
        assertThat(response.lines().get(0).categoryKind()).isEqualTo(EExpenseKind.COST_OF_GOODS);

        assertThat(response.payments()).hasSize(2);
        assertThat(response.payments().get(1).status()).isEqualTo(EVendorPaymentStatus.VOIDED);
        assertThat(response.payments().get(1).voidReason()).isEqualTo("wrong bill");
        assertThat(response.payments().get(0).reference()).isEqualTo("MM-77");
    }

    @Test
    void anOpenBillPastItsDueDateIsOverdue() {
        assertThat(mapper.toSummary(bill(EVendorBillStatus.UNPAID, "0", TODAY.minusDays(1)), TODAY).overdue()).isTrue();
    }

    @Test
    void aBillDueTodayIsNotYetOverdue() {
        assertThat(mapper.toSummary(bill(EVendorBillStatus.UNPAID, "0", TODAY), TODAY).overdue()).isFalse();
    }

    @Test
    void aPaidBillIsNeverOverdue() {
        assertThat(mapper.toSummary(bill(EVendorBillStatus.PAID, "55000", TODAY.minusDays(30)), TODAY).overdue()).isFalse();
    }

    @Test
    void aBillWithNoDueDateIsNeverOverdue() {
        assertThat(mapper.toSummary(bill(EVendorBillStatus.UNPAID, "0", null), TODAY).overdue()).isFalse();
    }

    @Test
    void theSummaryLeavesOutLinesAndPaymentsButKeepsTheMoney() {
        VendorBillSummaryResponse summary = mapper.toSummary(bill(EVendorBillStatus.PARTIALLY_PAID, "20000", TODAY), TODAY);

        assertThat(summary.vendorName()).isEqualTo("Fresh Farms");
        assertThat(summary.totalAmount()).isEqualByComparingTo("55000");
        assertThat(summary.amountPaid()).isEqualByComparingTo("20000");
        assertThat(summary.balance()).isEqualByComparingTo("35000");
    }
}

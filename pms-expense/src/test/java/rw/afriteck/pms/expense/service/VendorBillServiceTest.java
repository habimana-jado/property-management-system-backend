package rw.afriteck.pms.expense.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import rw.afriteck.pms.common.enums.EPaymentMethod;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.exception.DuplicateResourceException;
import rw.afriteck.pms.common.exception.ForbiddenException;
import rw.afriteck.pms.common.exception.ResourceNotFoundException;
import rw.afriteck.pms.common.security.BranchAccessGuard;
import rw.afriteck.pms.common.tenant.HotelDirectory;
import rw.afriteck.pms.common.tenant.TenantContext;
import rw.afriteck.pms.expense.dtos.CreateVendorBillRequest;
import rw.afriteck.pms.expense.dtos.RecordVendorPaymentRequest;
import rw.afriteck.pms.expense.dtos.VendorBillLineRequest;
import rw.afriteck.pms.expense.dtos.VendorBillResponse;
import rw.afriteck.pms.expense.enums.EExpenseKind;
import rw.afriteck.pms.expense.enums.EVendorBillStatus;
import rw.afriteck.pms.expense.model.ExpenseCategory;
import rw.afriteck.pms.expense.model.Vendor;
import rw.afriteck.pms.expense.model.VendorBill;
import rw.afriteck.pms.expense.model.VendorPayment;
import rw.afriteck.pms.expense.repository.ExpenseCategoryRepository;
import rw.afriteck.pms.expense.repository.VendorBillRepository;
import rw.afriteck.pms.expense.repository.VendorPaymentRepository;
import rw.afriteck.pms.expense.repository.VendorRepository;
import rw.afriteck.pms.expense.security.ExpensePermissions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The vendor invoice with chickens and transport, paid in full, in part, or later. */
@ExtendWith(MockitoExtension.class)
class VendorBillServiceTest {

    @Mock VendorBillRepository billRepo;
    @Mock VendorPaymentRepository paymentRepo;
    @Mock VendorRepository vendorRepo;
    @Mock ExpenseCategoryRepository categoryRepo;
    @Mock BranchAccessGuard branchGuard;
    @Mock HotelDirectory hotelDirectory;

    private VendorBillService service;

    private final UUID hotelId = UUID.randomUUID();
    private Vendor vendor;
    private ExpenseCategory goods;
    private ExpenseCategory transport;
    private final List<VendorPayment> savedPayments = new ArrayList<>();
    private VendorBill savedBill;

    @BeforeEach
    void setUp() {
        TenantContext.set(hotelId);
        signInWith(ExpensePermissions.Code.PAYMENT_RECORD);
        service = new VendorBillService(billRepo, paymentRepo, vendorRepo, categoryRepo,
                branchGuard, hotelDirectory, new VendorBillMapper());

        vendor = new Vendor();
        vendor.setId(UUID.randomUUID());
        vendor.setName("Fresh Farms");
        goods = category("Stock purchases", EExpenseKind.COST_OF_GOODS);
        transport = category("Transport and delivery", EExpenseKind.COST_OF_GOODS);

        lenient().when(vendorRepo.findById(vendor.getId())).thenReturn(Optional.of(vendor));
        lenient().when(categoryRepo.findAllById(any())).thenAnswer(inv -> {
            Iterable<UUID> ids = inv.getArgument(0);
            Set<UUID> wanted = new HashSet<>();
            ids.forEach(wanted::add);
            return Stream.of(goods, transport).filter(c -> wanted.contains(c.getId())).toList();
        });
        lenient().when(billRepo.save(any(VendorBill.class))).thenAnswer(inv -> {
            VendorBill bill = inv.getArgument(0);
            bill.setId(UUID.randomUUID());
            savedBill = bill;
            return bill;
        });
        lenient().when(billRepo.findByIdForUpdate(any())).thenAnswer(inv -> Optional.ofNullable(savedBill));
        lenient().when(paymentRepo.save(any(VendorPayment.class))).thenAnswer(inv -> {
            VendorPayment payment = inv.getArgument(0);
            payment.setId(UUID.randomUUID());
            savedPayments.add(payment);
            return payment;
        });
        lenient().when(paymentRepo.findByBillIdOrderByCreatedAtAsc(any())).thenAnswer(inv -> List.copyOf(savedPayments));
        lenient().when(paymentRepo.findById(any())).thenAnswer(inv ->
                savedPayments.stream().filter(p -> p.getId().equals(inv.getArgument(0))).findFirst());
    }

    @AfterEach
    void cleanUp() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    // ---------------------------------------------------------------- helpers

    private void signInWith(String... authorities) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "user", null, Stream.of(authorities).map(SimpleGrantedAuthority::new).toList()));
    }

    private ExpenseCategory category(String name, EExpenseKind kind) {
        ExpenseCategory c = new ExpenseCategory();
        c.setId(UUID.randomUUID());
        c.setName(name);
        c.setKind(kind);
        return c;
    }

    private VendorBillLineRequest line(String description, ExpenseCategory category, String quantity, String unitPrice) {
        return new VendorBillLineRequest(description, category.getId(), new BigDecimal(quantity), new BigDecimal(unitPrice));
    }

    private RecordVendorPaymentRequest pay(String amount) {
        return new RecordVendorPaymentRequest(new BigDecimal(amount), EPaymentMethod.CASH, null, null);
    }

    private CreateVendorBillRequest request(UUID branchId, RecordVendorPaymentRequest payNow, VendorBillLineRequest... lines) {
        return new CreateVendorBillRequest(vendor.getId(), branchId, "INV-1", LocalDate.now(),
                LocalDate.now().plusDays(14), null, null, null, List.of(lines), payNow);
    }

    /** 20 chickens at 2,500 and 5,000 for transport: 55,000 in all. */
    private VendorBillResponse chickensAndTransport(RecordVendorPaymentRequest payNow) {
        return service.create(request(null, payNow,
                line("Chickens", goods, "20", "2500"),
                line("Transport", transport, "1", "5000")));
    }

    // ---------------------------------------------------------------- recording

    @Test
    void aBillWithGoodsAndTransportAddsUpItsLinesAndStartsUnpaid() {
        VendorBillResponse bill = chickensAndTransport(null);

        assertThat(bill.lines()).hasSize(2);
        assertThat(bill.subtotal()).isEqualByComparingTo("55000");
        assertThat(bill.totalAmount()).isEqualByComparingTo("55000");
        assertThat(bill.amountPaid()).isEqualByComparingTo("0");
        assertThat(bill.balance()).isEqualByComparingTo("55000");
        assertThat(bill.status()).isEqualTo(EVendorBillStatus.UNPAID);
        assertThat(bill.payments()).isEmpty();
    }

    @Test
    void taxIsAddedOnTopOfTheLines() {
        VendorBillResponse bill = service.create(new CreateVendorBillRequest(vendor.getId(), null, null,
                LocalDate.now(), null, new BigDecimal("9900"), null, null,
                List.of(line("Chickens", goods, "20", "2500")), null));

        assertThat(bill.subtotal()).isEqualByComparingTo("50000");
        assertThat(bill.taxAmount()).isEqualByComparingTo("9900");
        assertThat(bill.totalAmount()).isEqualByComparingTo("59900");
    }

    @Test
    void payingInFullOnDeliveryMarksTheBillPaid() {
        VendorBillResponse bill = chickensAndTransport(pay("55000"));

        assertThat(bill.status()).isEqualTo(EVendorBillStatus.PAID);
        assertThat(bill.amountPaid()).isEqualByComparingTo("55000");
        assertThat(bill.balance()).isEqualByComparingTo("0");
        assertThat(bill.payments()).hasSize(1);
    }

    @Test
    void aPartPaymentOnDeliveryLeavesTheBalanceOwing() {
        VendorBillResponse bill = chickensAndTransport(pay("20000"));

        assertThat(bill.status()).isEqualTo(EVendorBillStatus.PARTIALLY_PAID);
        assertThat(bill.balance()).isEqualByComparingTo("35000");
    }

    @Test
    void aPayNowNeedsThePaymentPermissionAndDoesNothingWithout() {
        signInWith(ExpensePermissions.Code.BILL_RECORD);

        assertThatThrownBy(() -> chickensAndTransport(pay("55000"))).isInstanceOf(ForbiddenException.class);

        verify(billRepo, never()).save(any());
    }

    @Test
    void aVendorInvoiceNumberCannotBeRecordedTwice() {
        when(billRepo.existsByVendorIdAndVendorInvoiceNoAndStatusNot(
                eq(vendor.getId()), eq("INV-1"), eq(EVendorBillStatus.CANCELLED))).thenReturn(true);

        assertThatThrownBy(() -> chickensAndTransport(null)).isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void anInactiveVendorIsRefused() {
        vendor.setStatus(ERecordStatus.INACTIVE);

        assertThatThrownBy(() -> chickensAndTransport(null)).isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void anInactiveCategoryIsRefused() {
        goods.setStatus(ERecordStatus.INACTIVE);

        assertThatThrownBy(() -> chickensAndTransport(null)).isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void aBillWorthNothingIsRefused() {
        assertThatThrownBy(() -> service.create(request(null, null, line("Free sample", goods, "1", "0.00"))))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void aDueDateBeforeTheBillDateIsRefused() {
        CreateVendorBillRequest backwards = new CreateVendorBillRequest(vendor.getId(), null, null,
                LocalDate.now(), LocalDate.now().minusDays(1), null, null, null,
                List.of(line("Chickens", goods, "1", "100")), null);

        assertThatThrownBy(() -> service.create(backwards)).isInstanceOf(BusinessRuleViolationException.class);
    }

    // ---------------------------------------------------------------- branches

    @Test
    void aBranchUserRecordsForTheirOwnBranchWhenNoneIsGiven() {
        UUID branchId = UUID.randomUUID();
        when(branchGuard.restrictedBranchId()).thenReturn(Optional.of(branchId));
        when(hotelDirectory.branchBelongsToHotel(branchId, hotelId)).thenReturn(true);

        VendorBillResponse bill = chickensAndTransport(null);

        assertThat(bill.branchId()).isEqualTo(branchId);
        verify(branchGuard).requireAccessTo(branchId);
    }

    @Test
    void aBranchOfAnotherHotelIsReportedAsNotFound() {
        UUID foreign = UUID.randomUUID();
        when(hotelDirectory.branchBelongsToHotel(foreign, hotelId)).thenReturn(false);

        assertThatThrownBy(() -> service.create(request(foreign, null, line("Chickens", goods, "1", "100"))))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ---------------------------------------------------------------- paying later

    @Test
    void paymentsAddUpToPaid() {
        UUID billId = chickensAndTransport(null).id();

        VendorBillResponse afterFirst = service.recordPayment(billId, pay("20000"));
        VendorBillResponse afterSecond = service.recordPayment(billId, pay("35000"));

        assertThat(afterFirst.status()).isEqualTo(EVendorBillStatus.PARTIALLY_PAID);
        assertThat(afterSecond.status()).isEqualTo(EVendorBillStatus.PAID);
        assertThat(afterSecond.payments()).hasSize(2);
    }

    @Test
    void aPaymentAboveTheBalanceIsRefusedAndRecordsNothing() {
        UUID billId = chickensAndTransport(null).id();

        assertThatThrownBy(() -> service.recordPayment(billId, pay("55000.01")))
                .isInstanceOf(BusinessRuleViolationException.class);

        assertThat(savedPayments).isEmpty();
        assertThat(savedBill.getAmountPaid()).isEqualByComparingTo("0");
    }

    @Test
    void aPaymentDatedInTheFutureIsRefused() {
        UUID billId = chickensAndTransport(null).id();
        RecordVendorPaymentRequest tomorrow = new RecordVendorPaymentRequest(
                new BigDecimal("100"), EPaymentMethod.CASH, null, LocalDate.now().plusDays(1));

        assertThatThrownBy(() -> service.recordPayment(billId, tomorrow))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void aPaidBillTakesNoMorePayments() {
        UUID billId = chickensAndTransport(pay("55000")).id();

        assertThatThrownBy(() -> service.recordPayment(billId, pay("1")))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    // ---------------------------------------------------------------- corrections

    @Test
    void voidingAPaymentReopensTheBalance() {
        VendorBillResponse paid = chickensAndTransport(pay("55000"));
        UUID paymentId = paid.payments().get(0).id();

        VendorBillResponse reopened = service.voidPayment(paid.id(), paymentId, "entered twice");

        assertThat(reopened.status()).isEqualTo(EVendorBillStatus.UNPAID);
        assertThat(reopened.amountPaid()).isEqualByComparingTo("0");
        assertThat(reopened.balance()).isEqualByComparingTo("55000");
    }

    @Test
    void voidingOneOfTwoPaymentsLeavesTheBillPartPaid() {
        UUID billId = chickensAndTransport(null).id();
        service.recordPayment(billId, pay("20000"));
        VendorBillResponse both = service.recordPayment(billId, pay("35000"));

        VendorBillResponse after = service.voidPayment(billId, both.payments().get(1).id(), "wrong amount");

        assertThat(after.status()).isEqualTo(EVendorBillStatus.PARTIALLY_PAID);
        assertThat(after.amountPaid()).isEqualByComparingTo("20000");
    }

    @Test
    void aPaymentCanOnlyBeVoidedOnce() {
        VendorBillResponse paid = chickensAndTransport(pay("55000"));
        UUID paymentId = paid.payments().get(0).id();
        service.voidPayment(paid.id(), paymentId, "entered twice");

        assertThatThrownBy(() -> service.voidPayment(paid.id(), paymentId, "again"))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void anUnpaidBillCanBeCancelled() {
        UUID billId = chickensAndTransport(null).id();

        VendorBillResponse cancelled = service.cancel(billId, "wrong vendor");

        assertThat(cancelled.status()).isEqualTo(EVendorBillStatus.CANCELLED);
        assertThat(cancelled.cancelReason()).isEqualTo("wrong vendor");
    }

    @Test
    void aBillWithPaymentsMustHaveThemVoidedBeforeItIsCancelled() {
        VendorBillResponse paid = chickensAndTransport(pay("20000"));

        assertThatThrownBy(() -> service.cancel(paid.id(), "wrong vendor"))
                .isInstanceOf(BusinessRuleViolationException.class);

        service.voidPayment(paid.id(), paid.payments().get(0).id(), "wrong bill");
        assertThat(service.cancel(paid.id(), "wrong vendor").status()).isEqualTo(EVendorBillStatus.CANCELLED);
    }

    @Test
    void aCancelledBillTakesNoPayments() {
        UUID billId = chickensAndTransport(null).id();
        service.cancel(billId, "wrong vendor");

        assertThatThrownBy(() -> service.recordPayment(billId, pay("100")))
                .isInstanceOf(BusinessRuleViolationException.class);
    }
}

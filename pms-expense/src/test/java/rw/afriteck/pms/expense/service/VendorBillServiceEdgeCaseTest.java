package rw.afriteck.pms.expense.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import rw.afriteck.pms.common.enums.EPaymentMethod;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.exception.ForbiddenException;
import rw.afriteck.pms.common.security.BranchAccessGuard;
import rw.afriteck.pms.common.tenant.HotelDirectory;
import rw.afriteck.pms.common.tenant.TenantContext;
import rw.afriteck.pms.expense.dtos.CreateVendorBillRequest;
import rw.afriteck.pms.expense.dtos.RecordVendorPaymentRequest;
import rw.afriteck.pms.expense.dtos.VendorBillLineRequest;
import rw.afriteck.pms.expense.dtos.VendorBillLineResponse;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** Rounding, ordering, small inputs and branch access: the cases the main test leaves out. */
@ExtendWith(MockitoExtension.class)
class VendorBillServiceEdgeCaseTest {

    @Mock VendorBillRepository billRepo;
    @Mock VendorPaymentRepository paymentRepo;
    @Mock VendorRepository vendorRepo;
    @Mock ExpenseCategoryRepository categoryRepo;
    @Mock BranchAccessGuard branchGuard;
    @Mock HotelDirectory hotelDirectory;

    private VendorBillService service;
    private Vendor vendor;
    private ExpenseCategory goods;
    private final List<VendorPayment> savedPayments = new ArrayList<>();

    @BeforeEach
    void setUp() {
        TenantContext.set(UUID.randomUUID());
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "user", null, List.of(new SimpleGrantedAuthority(ExpensePermissions.Code.PAYMENT_RECORD))));
        service = new VendorBillService(billRepo, paymentRepo, vendorRepo, categoryRepo,
                branchGuard, hotelDirectory, new VendorBillMapper());

        vendor = new Vendor();
        vendor.setId(UUID.randomUUID());
        vendor.setName("Fresh Farms");
        goods = new ExpenseCategory();
        goods.setId(UUID.randomUUID());
        goods.setName("Stock purchases");
        goods.setKind(EExpenseKind.COST_OF_GOODS);

        lenient().when(vendorRepo.findById(vendor.getId())).thenReturn(Optional.of(vendor));
        lenient().when(categoryRepo.findAllById(any())).thenReturn(List.of(goods));
        lenient().when(billRepo.save(any(VendorBill.class))).thenAnswer(inv -> {
            VendorBill bill = inv.getArgument(0);
            bill.setId(UUID.randomUUID());
            return bill;
        });
        lenient().when(paymentRepo.save(any(VendorPayment.class))).thenAnswer(inv -> {
            VendorPayment payment = inv.getArgument(0);
            payment.setId(UUID.randomUUID());
            savedPayments.add(payment);
            return payment;
        });
        lenient().when(paymentRepo.findByBillIdOrderByCreatedAtAsc(any())).thenAnswer(inv -> List.copyOf(savedPayments));
    }

    @AfterEach
    void cleanUp() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    private VendorBillLineRequest line(String description, String quantity, String unitPrice) {
        return new VendorBillLineRequest(description, goods.getId(), new BigDecimal(quantity), new BigDecimal(unitPrice));
    }

    private CreateVendorBillRequest request(String invoiceNo, RecordVendorPaymentRequest payNow, VendorBillLineRequest... lines) {
        return new CreateVendorBillRequest(vendor.getId(), null, invoiceNo, LocalDate.now(), null,
                null, null, null, List.of(lines), payNow);
    }

    /** A saved, unpaid bill of 1,000 that belongs to the given branch. */
    private VendorBill existingBillOn(UUID branchId) {
        VendorBill bill = new VendorBill();
        bill.setId(UUID.randomUUID());
        bill.setVendor(vendor);
        bill.setBranchId(branchId);
        bill.setBillDate(LocalDate.now());
        bill.setStatus(EVendorBillStatus.UNPAID);
        bill.setSubtotal(new BigDecimal("1000"));
        bill.setTotalAmount(new BigDecimal("1000"));
        bill.setAmountPaid(BigDecimal.ZERO);
        lenient().when(billRepo.findByIdForUpdate(bill.getId())).thenReturn(Optional.of(bill));
        lenient().when(billRepo.findById(bill.getId())).thenReturn(Optional.of(bill));
        return bill;
    }

    // ---------------------------------------------------------------- amounts

    @Test
    void aPayNowLargerThanTheWholeBillIsRefusedAndRecordsNoPayment() {
        RecordVendorPaymentRequest tooMuch = new RecordVendorPaymentRequest(
                new BigDecimal("1000.01"), EPaymentMethod.CASH, null, null);

        assertThatThrownBy(() -> service.create(request("INV-1", tooMuch, line("Chickens", "1", "1000"))))
                .isInstanceOf(BusinessRuleViolationException.class);

        assertThat(savedPayments).isEmpty();
    }

    @Test
    void lineTotalsAreRoundedHalfUpToTwoDecimals() {
        VendorBillResponse bill = service.create(request("INV-1", null,
                line("Odd price", "3", "0.335"),       // 1.005 -> 1.01
                line("Beef by the kilo", "0.5", "4000")));

        assertThat(bill.lines()).extracting(VendorBillLineResponse::lineTotal)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("1.01"), new BigDecimal("2000.00"));
        assertThat(bill.totalAmount()).isEqualByComparingTo("2001.01");
    }

    @Test
    void linesKeepTheOrderTheyWereEntered() {
        VendorBillResponse bill = service.create(request("INV-1", null,
                line("First", "1", "10"), line("Second", "1", "20"), line("Third", "1", "30")));

        assertThat(bill.lines()).extracting(VendorBillLineResponse::lineNo).containsExactly(1, 2, 3);
        assertThat(bill.lines()).extracting(VendorBillLineResponse::description)
                .containsExactly("First", "Second", "Third");
    }

    // ---------------------------------------------------------------- small inputs

    @Test
    void aBlankInvoiceNumberIsStoredAsNothingAndNotCheckedForDuplicates() {
        VendorBillResponse bill = service.create(request("   ", null, line("Chickens", "1", "100")));

        assertThat(bill.vendorInvoiceNo()).isNull();
        verify(billRepo, never()).existsByVendorIdAndVendorInvoiceNoAndStatusNot(any(), any(), any());
    }

    @Test
    void thePaymentReferenceIsTrimmedAndABackdatedPaymentIsAllowed() {
        RecordVendorPaymentRequest lastWeek = new RecordVendorPaymentRequest(
                new BigDecimal("100"), EPaymentMethod.MOBILE_MONEY, "  MM-123  ", LocalDate.now().minusDays(5));

        service.create(request("INV-1", lastWeek, line("Chickens", "1", "100")));

        ArgumentCaptor<VendorPayment> payment = ArgumentCaptor.forClass(VendorPayment.class);
        verify(paymentRepo).save(payment.capture());
        assertThat(payment.getValue().getReference()).isEqualTo("MM-123");
        assertThat(payment.getValue().getPaidOn()).isEqualTo(LocalDate.now().minusDays(5));
        assertThat(payment.getValue().getMethod()).isEqualTo(EPaymentMethod.MOBILE_MONEY);
    }

    // ---------------------------------------------------------------- branch access

    @Test
    void viewingABillChecksBranchAccess() {
        UUID branchId = UUID.randomUUID();
        VendorBill bill = existingBillOn(branchId);

        service.get(bill.getId());

        verify(branchGuard).requireAccessTo(branchId);
    }

    @Test
    void aBranchUserCannotPayVoidOrCancelAnotherBranchsBill() {
        UUID otherBranch = UUID.randomUUID();
        VendorBill bill = existingBillOn(otherBranch);
        doThrow(new ForbiddenException("BRANCH_MISMATCH", "You are not assigned to this branch"))
                .when(branchGuard).requireAccessTo(otherBranch);

        RecordVendorPaymentRequest payment = new RecordVendorPaymentRequest(
                new BigDecimal("100"), EPaymentMethod.CASH, null, null);

        assertThatThrownBy(() -> service.recordPayment(bill.getId(), payment)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.voidPayment(bill.getId(), UUID.randomUUID(), "mistake"))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.cancel(bill.getId(), "mistake")).isInstanceOf(ForbiddenException.class);

        assertThat(savedPayments).isEmpty();
        assertThat(bill.getStatus()).isEqualTo(EVendorBillStatus.UNPAID);
    }

    @Test
    void aHotelWideBillIsCheckedAgainstANullBranch() {
        VendorBill bill = existingBillOn(null);

        service.get(bill.getId());

        verify(branchGuard).requireAccessTo(null);
    }
}

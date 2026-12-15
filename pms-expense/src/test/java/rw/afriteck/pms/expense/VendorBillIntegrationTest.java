package rw.afriteck.pms.expense;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import rw.afriteck.pms.common.enums.EPaymentMethod;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.exception.ResourceNotFoundException;
import rw.afriteck.pms.common.security.BranchAccessGuard;
import rw.afriteck.pms.common.tenant.HotelDirectory;
import rw.afriteck.pms.common.tenant.HotelTenantIdentifierResolver;
import rw.afriteck.pms.common.tenant.TenantContext;
import rw.afriteck.pms.expense.dtos.BillFilter;
import rw.afriteck.pms.expense.dtos.CreateVendorBillRequest;
import rw.afriteck.pms.expense.dtos.RecordVendorPaymentRequest;
import rw.afriteck.pms.expense.dtos.VendorBillLineRequest;
import rw.afriteck.pms.expense.dtos.VendorBillResponse;
import rw.afriteck.pms.expense.dtos.VendorBillSummaryResponse;
import rw.afriteck.pms.expense.dtos.VendorPaymentResponse;
import rw.afriteck.pms.expense.enums.EExpenseKind;
import rw.afriteck.pms.expense.enums.EVendorBillStatus;
import rw.afriteck.pms.expense.enums.EVendorPaymentStatus;
import rw.afriteck.pms.expense.model.ExpenseCategory;
import rw.afriteck.pms.expense.model.Vendor;
import rw.afriteck.pms.expense.repository.ExpenseCategoryRepository;
import rw.afriteck.pms.expense.repository.VendorBillRepository;
import rw.afriteck.pms.expense.repository.VendorPaymentRepository;
import rw.afriteck.pms.expense.repository.VendorRepository;
import rw.afriteck.pms.expense.security.ExpensePermissions;
import rw.afriteck.pms.expense.service.VendorBillMapper;
import rw.afriteck.pms.expense.service.VendorBillService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** The bill service on a real database: transactions, row locks, filters and hotel isolation. */
@Testcontainers
@SpringBootTest(classes = VendorBillIntegrationTest.TestConfig.class,
                webEnvironment = SpringBootTest.WebEnvironment.NONE)
@DirtiesContext
class VendorBillIntegrationTest {

    @SpringBootConfiguration
    @EnableAutoConfiguration
    @Import({VendorBillService.class, VendorBillMapper.class})
    static class TestConfig {}

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        registry.add("spring.jpa.properties.hibernate.tenant_identifier_resolver",
                HotelTenantIdentifierResolver.class::getName);
    }

    // the two collaborators that live in other modules
    @MockitoBean BranchAccessGuard branchGuard;
    @MockitoBean HotelDirectory hotelDirectory;

    @Autowired VendorBillService service;
    @Autowired VendorRepository vendorRepo;
    @Autowired ExpenseCategoryRepository categoryRepo;
    @Autowired VendorBillRepository billRepo;
    @Autowired VendorPaymentRepository paymentRepo;
    @Autowired TransactionTemplate tx;

    private final UUID hotelA = UUID.randomUUID();
    private final UUID hotelB = UUID.randomUUID();

    @AfterEach
    void cleanUp() {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }

    // ---------------------------------------------------------------- helpers

    private <T> T inHotel(UUID hotelId, Supplier<T> work) {
        TenantContext.set(hotelId);
        try {
            return work.get();
        } finally {
            TenantContext.clear();
        }
    }

    private <T> T inTransaction(UUID hotelId, Supplier<T> work) {
        return inHotel(hotelId, () -> tx.execute(status -> work.get()));
    }

    private void signInWith(String... authorities) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("user", null,
                java.util.Arrays.stream(authorities).map(SimpleGrantedAuthority::new).toList()));
    }

    private record Fixture(Vendor vendor, ExpenseCategory goods, ExpenseCategory transport) {}

    private Fixture fixture(UUID hotelId, String vendorName) {
        return inTransaction(hotelId, () -> {
            Vendor vendor = new Vendor();
            vendor.setName(vendorName);
            String suffix = " (" + vendorName + ")";                 // category names are unique per hotel
            ExpenseCategory goods = new ExpenseCategory();
            goods.setName("Stock purchases" + suffix);
            goods.setKind(EExpenseKind.COST_OF_GOODS);
            ExpenseCategory transport = new ExpenseCategory();
            transport.setName("Transport and delivery" + suffix);
            transport.setKind(EExpenseKind.COST_OF_GOODS);
            return new Fixture(vendorRepo.save(vendor), categoryRepo.save(goods), categoryRepo.save(transport));
        });
    }

    private static RecordVendorPaymentRequest pay(String amount) {
        return new RecordVendorPaymentRequest(new BigDecimal(amount), EPaymentMethod.CASH, null, null);
    }

    /** 20 chickens at 2,500 and 5,000 for transport: 55,000 in all. */
    private CreateVendorBillRequest chickens(Fixture f, String invoiceNo, LocalDate billDate, LocalDate dueDate,
                                             RecordVendorPaymentRequest payNow) {
        return new CreateVendorBillRequest(f.vendor().getId(), null, invoiceNo, billDate, dueDate, null, null, null,
                List.of(new VendorBillLineRequest("Chickens", f.goods().getId(), new BigDecimal("20"), new BigDecimal("2500")),
                        new VendorBillLineRequest("Transport", f.transport().getId(), BigDecimal.ONE, new BigDecimal("5000"))),
                payNow);
    }

    private VendorBillResponse newBill(UUID hotelId, Fixture f, String invoiceNo) {
        return inHotel(hotelId, () -> service.create(
                chickens(f, invoiceNo, LocalDate.now(), LocalDate.now().plusDays(14), null)));
    }

    /** Each payment runs on its own thread, all released together, so they really do compete. */
    private List<Throwable> payAtTheSameTime(UUID hotelId, UUID billId, String... amounts) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(amounts.length);
        CountDownLatch ready = new CountDownLatch(amounts.length);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Throwable>> futures = new ArrayList<>();
        for (String amount : amounts) {
            futures.add(pool.submit(() -> {
                TenantContext.set(hotelId);
                try {
                    ready.countDown();
                    go.await();
                    service.recordPayment(billId, pay(amount));
                    return null;
                } catch (Throwable failure) {
                    return failure;
                } finally {
                    TenantContext.clear();
                }
            }));
        }
        ready.await();
        go.countDown();
        List<Throwable> outcomes = new ArrayList<>();
        for (Future<Throwable> future : futures) {
            outcomes.add(future.get(30, TimeUnit.SECONDS));
        }
        pool.shutdown();
        return outcomes;
    }

    // ---------------------------------------------------------------- the whole life of a bill

    @Test
    void aBillGoesFromUnpaidThroughAVoidedPaymentToPaid() {
        Fixture f = fixture(hotelA, "Fresh Farms");
        VendorBillResponse bill = newBill(hotelA, f, "INV-1");
        assertThat(bill.status()).isEqualTo(EVendorBillStatus.UNPAID);

        VendorBillResponse partPaid = inHotel(hotelA, () -> service.recordPayment(bill.id(), pay("20000")));
        assertThat(partPaid.status()).isEqualTo(EVendorBillStatus.PARTIALLY_PAID);
        assertThat(partPaid.balance()).isEqualByComparingTo("35000");

        VendorBillResponse reopened = inHotel(hotelA, () ->
                service.voidPayment(bill.id(), partPaid.payments().get(0).id(), "wrong bill"));
        assertThat(reopened.status()).isEqualTo(EVendorBillStatus.UNPAID);
        assertThat(reopened.amountPaid()).isEqualByComparingTo("0");

        VendorBillResponse settled = inHotel(hotelA, () -> service.recordPayment(bill.id(), pay("55000")));
        assertThat(settled.status()).isEqualTo(EVendorBillStatus.PAID);

        VendorBillResponse reloaded = inHotel(hotelA, () -> service.get(bill.id()));
        assertThat(reloaded.lines()).hasSize(2);
        assertThat(reloaded.payments()).extracting(VendorPaymentResponse::status)
                .containsExactlyInAnyOrder(EVendorPaymentStatus.VOIDED, EVendorPaymentStatus.COMPLETED);
    }

    @Test
    void aBillPaidOnDeliveryIsSavedTogetherWithItsPayment() {
        signInWith(ExpensePermissions.Code.PAYMENT_RECORD);
        Fixture f = fixture(hotelA, "Fresh Farms");

        VendorBillResponse bill = inHotel(hotelA, () -> service.create(
                chickens(f, "INV-1", LocalDate.now(), null, pay("55000"))));

        assertThat(bill.status()).isEqualTo(EVendorBillStatus.PAID);
        assertThat(bill.payments()).hasSize(1);
    }

    @Test
    void aPayNowLargerThanTheBillLeavesNothingBehind() {
        signInWith(ExpensePermissions.Code.PAYMENT_RECORD);
        Fixture f = fixture(hotelA, "Fresh Farms");

        assertThatThrownBy(() -> inHotel(hotelA, () -> service.create(
                chickens(f, "INV-1", LocalDate.now(), null, pay("60000")))))
                .isInstanceOf(BusinessRuleViolationException.class);

        // the bill was rolled back with the refused payment
        assertThat(inTransaction(hotelA, () -> billRepo.count())).isZero();
        assertThat(inTransaction(hotelA, () -> paymentRepo.count())).isZero();
    }

    // ---------------------------------------------------------------- two people at once

    @Test
    void twoPaymentsThatTogetherExceedTheBillCannotBothBeRecorded() throws Exception {
        Fixture f = fixture(hotelA, "Fresh Farms");
        VendorBillResponse bill = newBill(hotelA, f, "INV-1");    // 55,000

        List<Throwable> outcomes = payAtTheSameTime(hotelA, bill.id(), "40000", "40000");

        assertThat(outcomes).filteredOn(Objects::isNull).hasSize(1);
        assertThat(outcomes).filteredOn(Objects::nonNull).singleElement()
                .isInstanceOf(BusinessRuleViolationException.class);
        VendorBillResponse after = inHotel(hotelA, () -> service.get(bill.id()));
        assertThat(after.amountPaid()).isEqualByComparingTo("40000");
        assertThat(after.payments()).hasSize(1);
        assertThat(after.status()).isEqualTo(EVendorBillStatus.PARTIALLY_PAID);
    }

    @Test
    void twoPaymentsThatFitBothLandAndSettleTheBill() throws Exception {
        Fixture f = fixture(hotelA, "Fresh Farms");
        VendorBillResponse bill = newBill(hotelA, f, "INV-1");    // 55,000

        List<Throwable> outcomes = payAtTheSameTime(hotelA, bill.id(), "27500", "27500");

        assertThat(outcomes).containsOnlyNulls();
        VendorBillResponse after = inHotel(hotelA, () -> service.get(bill.id()));
        assertThat(after.status()).isEqualTo(EVendorBillStatus.PAID);
        assertThat(after.payments()).hasSize(2);
        assertThat(after.balance()).isEqualByComparingTo("0");
    }

    // ---------------------------------------------------------------- the list

    @Test
    void theListFiltersByStatusVendorDatesAndOverdue() {
        signInWith(ExpensePermissions.Code.PAYMENT_RECORD);
        Fixture farms = fixture(hotelA, "Fresh Farms");
        Fixture power = fixture(hotelA, "Power Co");
        LocalDate today = LocalDate.now();

        VendorBillResponse overdue = inHotel(hotelA, () -> service.create(
                chickens(farms, "OLD-1", today.minusDays(40), today.minusDays(10), null)));
        VendorBillResponse paid = inHotel(hotelA, () -> service.create(
                chickens(farms, "PAID-1", today.minusDays(5), today.plusDays(5), pay("55000"))));
        VendorBillResponse cancelled = inHotel(hotelA, () -> service.create(
                chickens(farms, "WRONG-1", today.minusDays(3), null, null)));
        inHotel(hotelA, () -> service.cancel(cancelled.id(), "wrong vendor"));
        VendorBillResponse other = inHotel(hotelA, () -> service.create(
                chickens(power, "POW-1", today.minusDays(2), today.plusDays(20), null)));

        PageRequest firstPage = PageRequest.of(0, 50, Sort.by("billDate").descending());
        BillFilter none = new BillFilter(null, null, null, null, null, false);

        assertThat(ids(inHotel(hotelA, () -> service.list(none, firstPage))))
                .containsExactly(other.id(), cancelled.id(), paid.id(), overdue.id());   // newest first

        assertThat(ids(inHotel(hotelA, () -> service.list(
                new BillFilter(EVendorBillStatus.PAID, null, null, null, null, false), firstPage))))
                .containsExactly(paid.id());

        assertThat(ids(inHotel(hotelA, () -> service.list(
                new BillFilter(null, null, null, null, null, true), firstPage))))
                .containsExactly(overdue.id());                    // only the unpaid bill past its due date

        assertThat(ids(inHotel(hotelA, () -> service.list(
                new BillFilter(null, power.vendor().getId(), null, null, null, false), firstPage))))
                .containsExactly(other.id());

        assertThat(ids(inHotel(hotelA, () -> service.list(
                new BillFilter(null, null, null, today.minusDays(10), today, false), firstPage))))
                .containsExactlyInAnyOrder(other.id(), cancelled.id(), paid.id());

        Page<VendorBillSummaryResponse> page = inHotel(hotelA, () -> service.list(none, firstPage));
        assertThat(page.getContent()).extracting(VendorBillSummaryResponse::vendorName)
                .contains("Fresh Farms", "Power Co");              // loaded without touching a closed session
    }

    @Test
    void aBranchUserSeesOnlyTheirOwnBranchsBills() {
        Fixture f = fixture(hotelA, "Fresh Farms");
        UUID branch = UUID.randomUUID();
        when(hotelDirectory.branchBelongsToHotel(any(), any())).thenReturn(true);

        VendorBillResponse hotelWide = newBill(hotelA, f, "WIDE-1");          // no branch: hotel-wide
        when(branchGuard.restrictedBranchId()).thenReturn(Optional.of(branch));
        VendorBillResponse mine = newBill(hotelA, f, "MINE-1");               // takes the user's own branch

        assertThat(hotelWide.branchId()).isNull();
        assertThat(mine.branchId()).isEqualTo(branch);
        BillFilter none = new BillFilter(null, null, null, null, null, false);
        assertThat(ids(inHotel(hotelA, () -> service.list(none, PageRequest.of(0, 50)))))
                .containsExactly(mine.id());
    }

    private static List<UUID> ids(Page<VendorBillSummaryResponse> page) {
        return page.getContent().stream().map(VendorBillSummaryResponse::id).toList();
    }

    // ---------------------------------------------------------------- hotels

    @Test
    void anotherHotelCannotSeePayOrCancelABill() {
        Fixture f = fixture(hotelA, "Fresh Farms");
        VendorBillResponse bill = newBill(hotelA, f, "INV-1");

        assertThatThrownBy(() -> inHotel(hotelB, () -> service.get(bill.id())))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> inHotel(hotelB, () -> service.recordPayment(bill.id(), pay("100"))))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> inHotel(hotelB, () -> service.cancel(bill.id(), "not yours")))
                .isInstanceOf(ResourceNotFoundException.class);

        assertThat(inHotel(hotelA, () -> service.get(bill.id())).status()).isEqualTo(EVendorBillStatus.UNPAID);
    }
}

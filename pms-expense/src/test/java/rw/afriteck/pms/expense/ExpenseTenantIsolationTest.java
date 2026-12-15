package rw.afriteck.pms.expense;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import rw.afriteck.pms.common.enums.EPaymentMethod;
import rw.afriteck.pms.common.tenant.HotelTenantIdentifierResolver;
import rw.afriteck.pms.common.tenant.TenantContext;
import rw.afriteck.pms.expense.enums.EExpenseKind;
import rw.afriteck.pms.expense.enums.EVendorBillStatus;
import rw.afriteck.pms.expense.model.ExpenseCategory;
import rw.afriteck.pms.expense.model.Vendor;
import rw.afriteck.pms.expense.model.VendorBill;
import rw.afriteck.pms.expense.model.VendorBillLine;
import rw.afriteck.pms.expense.model.VendorPayment;
import rw.afriteck.pms.expense.repository.ExpenseCategoryRepository;
import rw.afriteck.pms.expense.repository.VendorBillRepository;
import rw.afriteck.pms.expense.repository.VendorBillSpecs;
import rw.afriteck.pms.expense.repository.VendorPaymentRepository;
import rw.afriteck.pms.expense.repository.VendorRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
@SpringBootTest(classes = ExpenseTenantIsolationTest.TestConfig.class,
                webEnvironment = SpringBootTest.WebEnvironment.NONE)
@DirtiesContext
class ExpenseTenantIsolationTest {

    @SpringBootConfiguration
    @EnableAutoConfiguration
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

    @Autowired VendorRepository vendorRepo;
    @Autowired ExpenseCategoryRepository categoryRepo;
    @Autowired VendorBillRepository billRepo;
    @Autowired VendorPaymentRepository paymentRepo;
    @Autowired TransactionTemplate tx;

    private final UUID hotelA = UUID.randomUUID();
    private final UUID hotelB = UUID.randomUUID();

    @AfterEach
    void clearTenant() {
        TenantContext.clear();
    }

    private <T> T asHotel(UUID hotelId, Supplier<T> work) {
        TenantContext.set(hotelId);
        try {
            return tx.execute(status -> work.get());
        } finally {
            TenantContext.clear();
        }
    }

    private Vendor newVendor(String name) {
        Vendor v = new Vendor();
        v.setName(name);
        return v;
    }

    private record Chain(Vendor vendor, ExpenseCategory category, VendorBill bill, VendorPayment payment) {}

    /** Vendor -> category -> a bill with one line -> a part payment. Call it inside asHotel. */
    private Chain buildChain(String vendorName) {
        Vendor vendor = vendorRepo.save(newVendor(vendorName));

        ExpenseCategory category = new ExpenseCategory();
        category.setName("Stock purchases");
        category.setKind(EExpenseKind.COST_OF_GOODS);
        category = categoryRepo.save(category);

        VendorBill bill = new VendorBill();
        bill.setVendor(vendor);
        bill.setBillDate(LocalDate.now());
        bill.setStatus(EVendorBillStatus.PARTIALLY_PAID);
        bill.setSubtotal(new BigDecimal("55000"));
        bill.setTotalAmount(new BigDecimal("55000"));
        bill.setAmountPaid(new BigDecimal("20000"));
        VendorBillLine line = new VendorBillLine();
        line.setLineNo(1);
        line.setCategory(category);
        line.setDescription("Chickens");
        line.setQuantity(new BigDecimal("20"));
        line.setUnitPrice(new BigDecimal("2500"));
        line.setLineTotal(new BigDecimal("50000"));
        bill.addLine(line);
        bill = billRepo.save(bill);

        VendorPayment payment = new VendorPayment();
        payment.setBill(bill);
        payment.setAmount(new BigDecimal("20000"));
        payment.setMethod(EPaymentMethod.CASH);
        payment.setPaidOn(LocalDate.now());
        payment = paymentRepo.save(payment);

        return new Chain(vendor, category, bill, payment);
    }

    @Test
    void everyRowCarriesTheHotelFromTheContext() {
        Chain chain = asHotel(hotelA, () -> buildChain("Fresh Farms"));

        assertThat(chain.vendor().getHotelId()).isEqualTo(hotelA);
        assertThat(chain.category().getHotelId()).isEqualTo(hotelA);
        assertThat(chain.bill().getHotelId()).isEqualTo(hotelA);
        assertThat(chain.bill().getLines().get(0).getHotelId()).isEqualTo(hotelA);
        assertThat(chain.payment().getHotelId()).isEqualTo(hotelA);
    }

    @Test
    void anotherHotelSeesNothingOfTheChain() {
        Chain ofB = asHotel(hotelB, () -> buildChain("Fresh Farms"));
        Specification<VendorBill> everything = (root, query, cb) -> cb.conjunction();

        // sanity: the owner sees it all, so the empty results below mean something
        assertThat(asHotel(hotelB, () -> billRepo.findByIdForUpdate(ofB.bill().getId()))).isPresent();
        assertThat(asHotel(hotelB, () -> billRepo.findAll(everything, PageRequest.of(0, 10)).getTotalElements())).isEqualTo(1);
        assertThat(asHotel(hotelB, () -> billRepo.findOpenWithVendor(List.of(EVendorBillStatus.PARTIALLY_PAID)))).hasSize(1);

        assertThat(asHotel(hotelA, () -> vendorRepo.findById(ofB.vendor().getId()))).isEmpty();
        assertThat(asHotel(hotelA, () -> vendorRepo.existsByNameIgnoreCase("fresh farms"))).isFalse();
        assertThat(asHotel(hotelA, () -> billRepo.findById(ofB.bill().getId()))).isEmpty();
        assertThat(asHotel(hotelA, () -> billRepo.findByIdForUpdate(ofB.bill().getId()))).isEmpty();
        assertThat(asHotel(hotelA, () -> billRepo.findAll(everything, PageRequest.of(0, 10)).getTotalElements())).isZero();
        assertThat(asHotel(hotelA, () -> billRepo.findAll(VendorBillSpecs.vendor(ofB.vendor().getId()), PageRequest.of(0, 10))
                .getTotalElements())).isZero();
        assertThat(asHotel(hotelA, () -> billRepo.findOpenWithVendor(List.of(EVendorBillStatus.PARTIALLY_PAID)))).isEmpty();
        assertThat(asHotel(hotelA, () -> billRepo.findLinesInRange(EVendorBillStatus.CANCELLED,
                LocalDate.now().minusDays(1), LocalDate.now().plusDays(1)))).isEmpty();
        assertThat(asHotel(hotelA, () -> paymentRepo.findByBillIdOrderByCreatedAtAsc(ofB.bill().getId()))).isEmpty();
        assertThat(asHotel(hotelA, () -> categoryRepo.findByNameIgnoreCase("stock purchases"))).isEmpty();
    }

    @Test
    void theSameVendorNameIsAllowedInDifferentHotelsButNotWithinOne() {
        asHotel(hotelA, () -> vendorRepo.saveAndFlush(newVendor("Fresh Farms")));
        asHotel(hotelB, () -> vendorRepo.saveAndFlush(newVendor("Fresh Farms")));

        assertThatThrownBy(() -> asHotel(hotelA, () -> vendorRepo.saveAndFlush(newVendor("Fresh Farms"))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}

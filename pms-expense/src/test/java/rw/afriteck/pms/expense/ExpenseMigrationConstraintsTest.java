//package rw.afriteck.pms.expense;
//
//import org.junit.jupiter.api.BeforeAll;
//import org.junit.jupiter.api.Test;
//import org.junit.jupiter.api.TestInstance;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.boot.SpringBootConfiguration;
//import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
//import org.springframework.boot.test.context.SpringBootTest;
//import org.springframework.core.io.ClassPathResource;
//import org.springframework.dao.DataIntegrityViolationException;
//import org.springframework.jdbc.core.JdbcTemplate;
//import org.springframework.test.annotation.DirtiesContext;
//import org.springframework.test.context.DynamicPropertyRegistry;
//import org.springframework.test.context.DynamicPropertySource;
//import org.testcontainers.junit.jupiter.Container;
//import org.testcontainers.junit.jupiter.Testcontainers;
//import org.testcontainers.postgresql.PostgreSQLContainer;
//import rw.afriteck.pms.common.tenant.HotelTenantIdentifierResolver;
//
//import java.io.IOException;
//import java.math.BigDecimal;
//import java.nio.charset.StandardCharsets;
//import java.time.LocalDate;
//import java.util.UUID;
//
//import static org.assertj.core.api.Assertions.assertThatCode;
//import static org.assertj.core.api.Assertions.assertThatThrownBy;
//
///**
// * Runs the module's two migration files against a real PostgreSQL and checks the rules the database itself enforces,
// * even if the service layer is bypassed. The hotels table is a one-column stand-in for the property module's table.
// */
//@Testcontainers
//@TestInstance(TestInstance.Lifecycle.PER_CLASS)
//@SpringBootTest(classes = ExpenseMigrationConstraintsTest.TestConfig.class,
//                webEnvironment = SpringBootTest.WebEnvironment.NONE)
//@DirtiesContext
//class ExpenseMigrationConstraintsTest {
//
//    @SpringBootConfiguration
//    @EnableAutoConfiguration
//    static class TestConfig {}
//
//    @Container
//    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");
//
//    @DynamicPropertySource
//    static void properties(DynamicPropertyRegistry registry) {
//        registry.add("spring.datasource.url", postgres::getJdbcUrl);
//        registry.add("spring.datasource.username", postgres::getUsername);
//        registry.add("spring.datasource.password", postgres::getPassword);
//        registry.add("spring.jpa.hibernate.ddl-auto", () -> "none");
//        registry.add("spring.jpa.properties.hibernate.tenant_identifier_resolver",
//                HotelTenantIdentifierResolver.class::getName);
//    }
//
//    @Autowired JdbcTemplate jdbc;
//
//    @BeforeAll
//    void applyTheMigrations() throws IOException {
//        jdbc.execute("create table hotels (id uuid primary key)");
//        jdbc.execute(read("db/migration/V20261125_001__expense_baseline.sql"));
//        jdbc.execute(read("db/migration/V20261125_002__expense_integrity.sql"));
//    }
//
//    private static String read(String path) throws IOException {
//        return new String(new ClassPathResource(path).getInputStream().readAllBytes(), StandardCharsets.UTF_8);
//    }
//
//    // ---------------------------------------------------------------- helpers
//
//    private UUID hotel() {
//        UUID id = UUID.randomUUID();
//        jdbc.update("insert into hotels (id) values (?)", id);
//        return id;
//    }
//
//    private UUID vendor(UUID hotel, String name) {
//        UUID id = UUID.randomUUID();
//        jdbc.update("insert into expense_vendor (id, hotel_id, name, status) values (?, ?, ?, 'ACTIVE')", id, hotel, name);
//        return id;
//    }
//
//    private UUID category(UUID hotel, String name) {
//        UUID id = UUID.randomUUID();
//        jdbc.update("insert into expense_category (id, hotel_id, name, kind, status) values (?, ?, ?, 'OPERATING', 'ACTIVE')",
//                id, hotel, name);
//        return id;
//    }
//
//    private static BigDecimal n(String value) {
//        return new BigDecimal(value);
//    }
//
//    private UUID bill(UUID hotel, UUID vendor, String invoiceNo, LocalDate billDate, LocalDate dueDate, String status,
//                      String subtotal, String tax, String total, String paid) {
//        UUID id = UUID.randomUUID();
//        jdbc.update("""
//                insert into expense_vendor_bill (id, hotel_id, vendor_id, vendor_invoice_no, bill_date, due_date, status,
//                                                 subtotal, tax_amount, total_amount, amount_paid)
//                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
//                id, hotel, vendor, invoiceNo, billDate, dueDate, status, n(subtotal), n(tax), n(total), n(paid));
//        return id;
//    }
//
//    private UUID unpaidBill(UUID hotel, UUID vendor, String invoiceNo) {
//        return bill(hotel, vendor, invoiceNo, LocalDate.now(), null, "UNPAID", "100", "0", "100", "0");
//    }
//
//    private void line(UUID hotel, UUID bill, UUID category, String quantity, String unitPrice, String lineTotal) {
//        jdbc.update("""
//                insert into expense_vendor_bill_line (id, hotel_id, bill_id, category_id, line_no, description,
//                                                      quantity, unit_price, line_total)
//                values (?, ?, ?, ?, 1, 'x', ?, ?, ?)""",
//                UUID.randomUUID(), hotel, bill, category, n(quantity), n(unitPrice), n(lineTotal));
//    }
//
//    private void payment(UUID hotel, UUID bill, String amount, String status) {
//        jdbc.update("""
//                insert into expense_vendor_payment (id, hotel_id, bill_id, amount, method, paid_on, status)
//                values (?, ?, ?, ?, 'CASH', ?, ?)""",
//                UUID.randomUUID(), hotel, bill, n(amount), LocalDate.now(), status);
//    }
//
//    private static void rejected(Runnable insert) {
//        assertThatThrownBy(insert::run).isInstanceOf(DataIntegrityViolationException.class);
//    }
//
//    // ---------------------------------------------------------------- bill amounts and status
//
//    @Test
//    void aValidUnpaidBillAndAValidPartPaidBillAreAccepted() {
//        UUID hotel = hotel();
//        UUID vendor = vendor(hotel, "Fresh Farms");
//
//        assertThatCode(() -> bill(hotel, vendor, "A-1", LocalDate.now(), null, "UNPAID", "50000", "5000", "55000", "0"))
//                .doesNotThrowAnyException();
//        assertThatCode(() -> bill(hotel, vendor, "A-2", LocalDate.now(), null, "PARTIALLY_PAID", "55000", "0", "55000", "20000"))
//                .doesNotThrowAnyException();
//        assertThatCode(() -> bill(hotel, vendor, "A-3", LocalDate.now(), null, "PAID", "100", "0", "100", "100"))
//                .doesNotThrowAnyException();
//    }
//
//    @Test
//    void theStatusMustAgreeWithTheAmountsPaid() {
//        UUID hotel = hotel();
//        UUID vendor = vendor(hotel, "Fresh Farms");
//
//        rejected(() -> bill(hotel, vendor, null, LocalDate.now(), null, "PAID", "100", "0", "100", "0"));
//        rejected(() -> bill(hotel, vendor, null, LocalDate.now(), null, "UNPAID", "100", "0", "100", "40"));
//        rejected(() -> bill(hotel, vendor, null, LocalDate.now(), null, "PARTIALLY_PAID", "100", "0", "100", "100"));
//        rejected(() -> bill(hotel, vendor, null, LocalDate.now(), null, "PARTIALLY_PAID", "100", "0", "100", "0"));
//    }
//
//    @Test
//    void aBillCanNeverBeOverpaid() {
//        UUID hotel = hotel();
//        UUID vendor = vendor(hotel, "Fresh Farms");
//
//        rejected(() -> bill(hotel, vendor, null, LocalDate.now(), null, "PAID", "100", "0", "100", "150"));
//    }
//
//    @Test
//    void aCancelledBillCannotHoldPayments() {
//        UUID hotel = hotel();
//        UUID vendor = vendor(hotel, "Fresh Farms");
//
//        rejected(() -> bill(hotel, vendor, null, LocalDate.now(), null, "CANCELLED", "100", "0", "100", "50"));
//        assertThatCode(() -> bill(hotel, vendor, null, LocalDate.now(), null, "CANCELLED", "100", "0", "100", "0"))
//                .doesNotThrowAnyException();
//    }
//
//    @Test
//    void theTotalMustBeWorthSomethingAndEqualSubtotalPlusTax() {
//        UUID hotel = hotel();
//        UUID vendor = vendor(hotel, "Fresh Farms");
//
//        rejected(() -> bill(hotel, vendor, null, LocalDate.now(), null, "UNPAID", "100", "10", "100", "0"));
//        rejected(() -> bill(hotel, vendor, null, LocalDate.now(), null, "UNPAID", "0", "0", "0", "0"));
//        rejected(() -> bill(hotel, vendor, null, LocalDate.now(), null, "UNPAID", "-5", "0", "-5", "0"));
//    }
//
//    @Test
//    void aDueDateBeforeTheBillDateIsRejected() {
//        UUID hotel = hotel();
//        UUID vendor = vendor(hotel, "Fresh Farms");
//
//        rejected(() -> bill(hotel, vendor, null, LocalDate.now(), LocalDate.now().minusDays(1), "UNPAID", "100", "0", "100", "0"));
//        assertThatCode(() -> bill(hotel, vendor, null, LocalDate.now(), LocalDate.now(), "UNPAID", "100", "0", "100", "0"))
//                .doesNotThrowAnyException();
//    }
//
//    // ---------------------------------------------------------------- invoice numbers
//
//    @Test
//    void aVendorInvoiceNumberCannotBeRecordedTwiceForTheSameVendor() {
//        UUID hotel = hotel();
//        UUID vendor = vendor(hotel, "Fresh Farms");
//        unpaidBill(hotel, vendor, "INV-1");
//
//        rejected(() -> unpaidBill(hotel, vendor, "INV-1"));
//    }
//
//    @Test
//    void theNumberOfACancelledBillCanBeUsedAgain() {
//        UUID hotel = hotel();
//        UUID vendor = vendor(hotel, "Fresh Farms");
//        UUID first = unpaidBill(hotel, vendor, "INV-1");
//        jdbc.update("update expense_vendor_bill set status = 'CANCELLED' where id = ?", first);
//
//        assertThatCode(() -> unpaidBill(hotel, vendor, "INV-1")).doesNotThrowAnyException();
//    }
//
//    @Test
//    void theSameNumberIsFineForAnotherVendorAndBillsWithoutANumberNeverClash() {
//        UUID hotel = hotel();
//        UUID farms = vendor(hotel, "Fresh Farms");
//        UUID power = vendor(hotel, "Power Co");
//        unpaidBill(hotel, farms, "INV-1");
//
//        assertThatCode(() -> unpaidBill(hotel, power, "INV-1")).doesNotThrowAnyException();
//        assertThatCode(() -> unpaidBill(hotel, farms, null)).doesNotThrowAnyException();
//        assertThatCode(() -> unpaidBill(hotel, farms, null)).doesNotThrowAnyException();
//    }
//
//    // ---------------------------------------------------------------- names
//
//    @Test
//    void vendorNamesAreUniquePerHotelIgnoringCaseButNotAcrossHotels() {
//        UUID hotelA = hotel();
//        UUID hotelB = hotel();
//        vendor(hotelA, "Fresh Farms");
//
//        rejected(() -> vendor(hotelA, "Fresh Farms"));
//        rejected(() -> vendor(hotelA, "fresh farms"));
//        assertThatCode(() -> vendor(hotelB, "Fresh Farms")).doesNotThrowAnyException();
//    }
//
//    @Test
//    void categoryNamesAreUniquePerHotelIgnoringCaseAndKindIsChecked() {
//        UUID hotelA = hotel();
//        UUID hotelB = hotel();
//        category(hotelA, "Rent");
//
//        rejected(() -> category(hotelA, "RENT"));
//        assertThatCode(() -> category(hotelB, "Rent")).doesNotThrowAnyException();
//        rejected(() -> jdbc.update(
//                "insert into expense_category (id, hotel_id, name, kind, status) values (?, ?, 'Odd', 'SOMETHING', 'ACTIVE')",
//                UUID.randomUUID(), hotelA));
//    }
//
//    // ---------------------------------------------------------------- lines and payments
//
//    @Test
//    void aLineNeedsAPositiveQuantityAndAPriceThatIsNotNegative() {
//        UUID hotel = hotel();
//        UUID vendor = vendor(hotel, "Fresh Farms");
//        UUID category = category(hotel, "Stock purchases");
//        UUID bill = unpaidBill(hotel, vendor, "INV-1");
//
//        rejected(() -> line(hotel, bill, category, "0", "10", "0"));
//        rejected(() -> line(hotel, bill, category, "1", "-5", "0"));
//        assertThatCode(() -> line(hotel, bill, category, "20", "2500", "50000")).doesNotThrowAnyException();
//    }
//
//    @Test
//    void aPaymentMustBePositiveAndHaveAKnownStatus() {
//        UUID hotel = hotel();
//        UUID vendor = vendor(hotel, "Fresh Farms");
//        UUID bill = unpaidBill(hotel, vendor, "INV-1");
//
//        rejected(() -> payment(hotel, bill, "0", "COMPLETED"));
//        rejected(() -> payment(hotel, bill, "-10", "COMPLETED"));
//        rejected(() -> payment(hotel, bill, "10", "LOST"));
//        assertThatCode(() -> payment(hotel, bill, "10", "COMPLETED")).doesNotThrowAnyException();
//        assertThatCode(() -> payment(hotel, bill, "10", "VOIDED")).doesNotThrowAnyException();
//    }
//
//    @Test
//    void aPaymentCannotPointAtABillThatDoesNotExist() {
//        UUID hotel = hotel();
//
//        rejected(() -> payment(hotel, UUID.randomUUID(), "10", "COMPLETED"));
//    }
//
//    // ---------------------------------------------------------------- hotels
//
//    @Test
//    void everyTableRefusesAHotelThatDoesNotExist() {
//        UUID ghost = UUID.randomUUID();
//
//        rejected(() -> vendor(ghost, "Ghost Vendor"));
//        rejected(() -> category(ghost, "Ghost Category"));
//    }
//}

package rw.afriteck.pms.web.pos;

import org.junit.jupiter.api.Test;
import rw.afriteck.pms.common.enums.EPaymentMethod;
import rw.afriteck.pms.pos.dtos.POSSaleSummaryResponse;
import rw.afriteck.pms.pos.dtos.TenderRequest;
import rw.afriteck.pms.pos.enums.ESaleStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PosWebRulesTest {

    private static PayForm.Line line(EPaymentMethod m, String amount, String ref) {
        PayForm.Line l = new PayForm.Line();
        l.setMethod(m);
        l.setAmount(amount == null ? null : new BigDecimal(amount));
        l.setReference(ref);
        return l;
    }

    @Test
    void tender_lines_without_an_amount_are_ignored() {
        PayForm form = new PayForm();
        form.getTenders().add(line(EPaymentMethod.CASH, "1000.00", null));
        form.getTenders().add(line(EPaymentMethod.CARD, null, null));
        form.getTenders().add(line(EPaymentMethod.MOBILE_MONEY, "0.00", null));

        List<TenderRequest> out = form.tenderRequests();

        assertThat(out).hasSize(1);
        assertThat(out.getFirst().method()).isEqualTo(EPaymentMethod.CASH);
    }

    @Test
    void a_blank_reference_becomes_null_and_a_missing_method_defaults_to_cash() {
        PayForm form = new PayForm();
        form.getTenders().add(line(null, "500", "   "));

        TenderRequest t = form.tenderRequests().getFirst();

        assertThat(t.reference()).isNull();
        assertThat(t.method()).isEqualTo(EPaymentMethod.CASH);
    }

    @Test
    void split_tenders_add_up() {
        PayForm form = new PayForm();
        form.getTenders().add(line(EPaymentMethod.CASH, "700.50", null));
        form.getTenders().add(line(EPaymentMethod.MOBILE_MONEY, "299.50", "MM-1"));

        assertThat(form.total()).isEqualByComparingTo("1000.00");
    }

    @Test
    void credit_form_without_an_upfront_amount_has_no_tender() {
        CreditPayForm form = new CreditPayForm();
        form.setDueDate(LocalDate.now().plusDays(30));
        form.getTenders().add(line(EPaymentMethod.CASH, null, null));

        assertThat(form.tenderRequests()).isEmpty();
    }

    @Test
    void credit_form_accepts_a_part_payment_in_two_methods() {
        CreditPayForm form = new CreditPayForm();
        form.getTenders().add(line(EPaymentMethod.CASH, "300.00", null));
        form.getTenders().add(line(EPaymentMethod.MOBILE_MONEY, "200.00", "MM-7"));

        assertThat(form.tenderRequests()).hasSize(2);
        assertThat(form.tenderRequests().stream().map(TenderRequest::amount).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo("500.00");
    }

    private static POSSaleSummaryResponse sale(ESaleStatus status, String total) {
        return new POSSaleSummaryResponse(UUID.randomUUID(), "S", UUID.randomUUID(), null, status,
                new BigDecimal(total), null, null, UUID.randomUUID());
    }

    @Test
    void shift_totals_count_paid_and_credit_sales_apart_and_ignore_cancelled_ones_as_revenue() {
        SessionController.Totals t = SessionController.totals(List.of(
                sale(ESaleStatus.COMPLETED, "1000.00"),
                sale(ESaleStatus.COMPLETED, "500.00"),
                sale(ESaleStatus.ON_CREDIT, "300.00"),
                sale(ESaleStatus.CANCELLED, "900.00"),
                sale(ESaleStatus.HELD, "200.00")));

        assertThat(t.completedCount()).isEqualTo(2);
        assertThat(t.completedTotal()).isEqualByComparingTo("1500.00");
        assertThat(t.creditTotal()).isEqualByComparingTo("300.00");
        assertThat(t.cancelledCount()).isEqualTo(1);
        assertThat(t.openCount()).isEqualTo(1);
    }

    @Test
    void shift_collected_totals_split_by_method_and_include_credit() {
        var cash = new rw.afriteck.pms.payment.dtos.PaymentRecord(UUID.randomUUID(), new BigDecimal("300.00"), EPaymentMethod.CASH,
                rw.afriteck.pms.payment.enums.EPaymentStatus.COMPLETED, null, null);
        var momo = new rw.afriteck.pms.payment.dtos.PaymentRecord(UUID.randomUUID(), new BigDecimal("200.00"), EPaymentMethod.MOBILE_MONEY,
                rw.afriteck.pms.payment.enums.EPaymentStatus.COMPLETED, null, null);
        var card = new rw.afriteck.pms.payment.dtos.PaymentRecord(UUID.randomUUID(), new BigDecimal("50.00"), EPaymentMethod.CARD,
                rw.afriteck.pms.payment.enums.EPaymentStatus.COMPLETED, null, null);

        SessionController.Collected c = SessionController.collected(List.of(
                new rw.afriteck.pms.pos.dtos.POSSalePaymentsResponse(List.of(cash, momo), new BigDecimal("500.00"), new BigDecimal("500.00")),
                new rw.afriteck.pms.pos.dtos.POSSalePaymentsResponse(List.of(card), new BigDecimal("50.00"), BigDecimal.ZERO)));

        assertThat(c.cash()).isEqualByComparingTo("300.00");
        assertThat(c.mobileMoney()).isEqualByComparingTo("200.00");
        assertThat(c.card()).isEqualByComparingTo("50.00");
        assertThat(c.credit()).isEqualByComparingTo("500.00");
    }
}

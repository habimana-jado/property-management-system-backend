package rw.afriteck.pms.pos.service.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rw.afriteck.pms.common.enums.EPayableType;
import rw.afriteck.pms.common.enums.EPaymentMethod;
import rw.afriteck.pms.payment.dtos.PaymentRecord;
import rw.afriteck.pms.payment.enums.EPaymentStatus;
import rw.afriteck.pms.payment.service.impl.PaymentService;
import rw.afriteck.pms.pos.dtos.POSSalePaymentsResponse;
import rw.afriteck.pms.pos.enums.ESaleStatus;
import rw.afriteck.pms.pos.model.POSSale;
import rw.afriteck.pms.pos.repository.POSSaleRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class POSSalePaymentsTest {

    @Mock POSSaleRepository saleRepo;
    @Mock PaymentService paymentService;
    @Mock PosBranchAccess branchAccess;
    @InjectMocks POSSaleServiceImpl saleService;

    private POSSale sale(ESaleStatus status, String total) {
        POSSale s = new POSSale();
        s.setId(UUID.randomUUID());
        s.setHotelBranchId(UUID.randomUUID());
        s.setStatus(status);
        s.setGrandTotal(new BigDecimal(total));
        return s;
    }

    private PaymentRecord paid(EPaymentMethod m, String amount, EPaymentStatus status) {
        return new PaymentRecord(UUID.randomUUID(), new BigDecimal(amount), m, status, Instant.now(), null);
    }

    @SuppressWarnings("unchecked")
    @Test
    void a_split_sale_lists_each_method_and_the_amount_put_on_credit() {
        POSSale credit = sale(ESaleStatus.ON_CREDIT, "1000.00");
        POSSale cash = sale(ESaleStatus.COMPLETED, "500.00");
        when(saleRepo.findAllById(any())).thenReturn(List.of(credit, cash));
        when(paymentService.listPayments(any(Collection.class), eq(EPayableType.POS_SALE))).thenReturn(Map.of(
                credit.getId(), List.of(paid(EPaymentMethod.CASH, "300.00", EPaymentStatus.COMPLETED),
                        paid(EPaymentMethod.MOBILE_MONEY, "200.00", EPaymentStatus.COMPLETED)),
                cash.getId(), List.of(paid(EPaymentMethod.CASH, "500.00", EPaymentStatus.COMPLETED))));

        Map<UUID, POSSalePaymentsResponse> out = saleService.paymentsOf(List.of(credit.getId(), cash.getId()));

        POSSalePaymentsResponse split = out.get(credit.getId());
        assertThat(split.lines()).hasSize(2);
        assertThat(split.paid()).isEqualByComparingTo("500.00");
        assertThat(split.onCredit()).isEqualByComparingTo("500.00");

        POSSalePaymentsResponse plain = out.get(cash.getId());
        assertThat(plain.paid()).isEqualByComparingTo("500.00");
        assertThat(plain.onCredit()).isEqualByComparingTo("0.00");
    }

    @SuppressWarnings("unchecked")
    @Test
    void voided_payments_are_left_out_and_a_sale_with_none_shows_nothing_paid() {
        POSSale s = sale(ESaleStatus.HELD, "800.00");
        when(saleRepo.findAllById(any())).thenReturn(List.of(s));
        when(paymentService.listPayments(any(Collection.class), eq(EPayableType.POS_SALE)))
                .thenReturn(Map.of(s.getId(), List.of(paid(EPaymentMethod.CARD, "100.00", EPaymentStatus.VOIDED))));

        POSSalePaymentsResponse r = saleService.paymentsOf(List.of(s.getId())).get(s.getId());

        assertThat(r.lines()).isEmpty();
        assertThat(r.paid()).isEqualByComparingTo("0.00");
        assertThat(r.onCredit()).isEqualByComparingTo("0.00");
    }
}

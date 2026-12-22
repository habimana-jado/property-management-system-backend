package rw.afriteck.pms.restaurant.service.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rw.afriteck.pms.common.enums.EPayableType;
import rw.afriteck.pms.common.enums.EPaymentMethod;
import rw.afriteck.pms.common.exception.ResourceNotFoundException;
import rw.afriteck.pms.credit.dtos.CreditGrant;
import rw.afriteck.pms.credit.service.CreditService;
import rw.afriteck.pms.payment.dtos.PaymentTotal;
import rw.afriteck.pms.payment.service.PaymentService;
import rw.afriteck.pms.restaurant.dtos.CashierTakings;
import rw.afriteck.pms.restaurant.dtos.TakingsSummary;
import rw.afriteck.pms.restaurant.model.Restaurant;
import rw.afriteck.pms.restaurant.model.TableBill;
import rw.afriteck.pms.restaurant.model.TableMaster;
import rw.afriteck.pms.restaurant.repository.RestaurantRepo;
import rw.afriteck.pms.restaurant.repository.TableBillRepo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RestaurantTakingsServiceImplTest {

    @Mock RestaurantRepo restaurantRepo;
    @Mock TableBillRepo tableBillRepo;
    @Mock PaymentService paymentService;
    @Mock CreditService creditService;
    @Mock RestaurantBranchAccess branchAccess;
    @InjectMocks RestaurantTakingsServiceImpl service;

    private final Instant from = Instant.parse("2027-03-10T00:00:00Z");
    private final Instant to = Instant.parse("2027-03-11T00:00:00Z");
    private final UUID grill = UUID.randomUUID();
    private final UUID bar = UUID.randomUUID();
    private final UUID anna = UUID.randomUUID();
    private final UUID ben = UUID.randomUUID();

    private TableBill billOf(UUID restaurantId) {
        Restaurant r = new Restaurant();
        r.setId(restaurantId);
        TableMaster t = new TableMaster();
        t.setRestaurant(r);
        TableBill b = new TableBill();
        b.setId(UUID.randomUUID());
        b.setTableMaster(t);
        return b;
    }

    private void restaurantExists() {
        Restaurant r = new Restaurant();
        r.setId(grill);
        when(restaurantRepo.findById(grill)).thenReturn(Optional.of(r));
    }

    private static BigDecimal d(String v) { return new BigDecimal(v); }

    @Test
    void sumsEachCashiersPaymentsByMethodAndLeavesOtherRestaurantsOut() {
        restaurantExists();
        TableBill g1 = billOf(grill), g2 = billOf(grill), other = billOf(bar);
        when(paymentService.totalsBetween(EPayableType.TABLE_BILL, from, to)).thenReturn(List.of(
                new PaymentTotal(g1.getId(), EPaymentMethod.CASH, anna, d("5000")),
                new PaymentTotal(g1.getId(), EPaymentMethod.MOBILE_MONEY, anna, d("2000")),
                new PaymentTotal(g2.getId(), EPaymentMethod.CASH, ben, d("3000")),
                new PaymentTotal(g2.getId(), EPaymentMethod.CARD, ben, d("1500")),
                new PaymentTotal(other.getId(), EPaymentMethod.CASH, anna, d("99999"))));
        when(creditService.grantsBetween(EPayableType.TABLE_BILL, from, to)).thenReturn(List.of());
        when(tableBillRepo.findAllById(any())).thenReturn(List.of(g1, g2, other));

        TakingsSummary s = service.takings(grill, from, to, null);

        assertThat(s.total().cash()).isEqualByComparingTo("8000");
        assertThat(s.total().mobileMoney()).isEqualByComparingTo("2000");
        assertThat(s.total().card()).isEqualByComparingTo("1500");
        assertThat(s.total().received()).isEqualByComparingTo("11500");
        assertThat(s.cashiers()).extracting(CashierTakings::userId).containsExactly(anna, ben);     // biggest first
        verify(branchAccess).require(any(Restaurant.class));
    }

    @Test
    void aCashierAsksOnlyForHisOwnFigures() {
        restaurantExists();
        TableBill g1 = billOf(grill);
        when(paymentService.totalsBetween(EPayableType.TABLE_BILL, from, to)).thenReturn(List.of(
                new PaymentTotal(g1.getId(), EPaymentMethod.CASH, anna, d("5000")),
                new PaymentTotal(g1.getId(), EPaymentMethod.CASH, ben, d("700"))));
        when(creditService.grantsBetween(EPayableType.TABLE_BILL, from, to)).thenReturn(List.of());
        when(tableBillRepo.findAllById(any())).thenReturn(List.of(g1));

        TakingsSummary s = service.takings(grill, from, to, ben);

        assertThat(s.total().cash()).isEqualByComparingTo("700");
        assertThat(s.cashiers()).hasSize(1);
    }

    @Test
    void creditIsCountedForTheUserWhoClosedTheBillAndIsNotMoneyReceived() {
        restaurantExists();
        TableBill g1 = billOf(grill);
        when(paymentService.totalsBetween(EPayableType.TABLE_BILL, from, to)).thenReturn(List.of());
        when(creditService.grantsBetween(EPayableType.TABLE_BILL, from, to))
                .thenReturn(List.of(new CreditGrant(g1.getId(), anna, d("8000"))));
        when(tableBillRepo.findAllById(any())).thenReturn(List.of(g1));

        TakingsSummary s = service.takings(grill, from, to, anna);

        assertThat(s.total().credit()).isEqualByComparingTo("8000");
        assertThat(s.total().received()).isEqualByComparingTo("0");
    }

    @Test
    void paymentsWithNoRecordedUserAreKeptUnderANullUser() {
        restaurantExists();
        TableBill g1 = billOf(grill);
        when(paymentService.totalsBetween(EPayableType.TABLE_BILL, from, to))
                .thenReturn(List.of(new PaymentTotal(g1.getId(), EPaymentMethod.CASH, null, d("1200"))));
        when(creditService.grantsBetween(EPayableType.TABLE_BILL, from, to)).thenReturn(List.of());
        when(tableBillRepo.findAllById(any())).thenReturn(List.of(g1));

        TakingsSummary s = service.takings(grill, from, to, null);

        assertThat(s.cashiers()).hasSize(1);
        assertThat(s.cashiers().get(0).userId()).isNull();
        assertThat(s.total().cash()).isEqualByComparingTo("1200");
    }

    @Test
    void aQuietDayIsAllZeros() {
        restaurantExists();
        when(paymentService.totalsBetween(EPayableType.TABLE_BILL, from, to)).thenReturn(List.of());
        when(creditService.grantsBetween(EPayableType.TABLE_BILL, from, to)).thenReturn(List.of());

        TakingsSummary s = service.takings(grill, from, to, null);

        assertThat(s.cashiers()).isEmpty();
        assertThat(s.total().received()).isEqualByComparingTo("0");
    }

    @Test
    void anUnknownRestaurantIsNotFound() {
        UUID id = UUID.randomUUID();
        when(restaurantRepo.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.takings(id, from, to, null)).isInstanceOf(ResourceNotFoundException.class);
    }
}

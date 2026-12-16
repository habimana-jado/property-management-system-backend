package rw.afriteck.pms.web.restaurant;

import org.junit.jupiter.api.Test;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.restaurant.dtos.TableBillItemSummary;
import rw.afriteck.pms.restaurant.dtos.TableBillResponse;
import rw.afriteck.pms.restaurant.dtos.TableMasterResponse;
import rw.afriteck.pms.restaurant.enums.EBillStatus;
import rw.afriteck.pms.restaurant.enums.ETableStatus;
import rw.afriteck.pms.restaurant.security.RestaurantPermissions.Code;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

class TableActionsTest {

    private static final Predicate<String> EVERYTHING = code -> true;
    private static final Predicate<String> NOTHING = code -> false;

    private static TableMasterResponse table(ETableStatus status) {
        return new TableMasterResponse(UUID.randomUUID(), "T1", 4, status, ERecordStatus.ACTIVE, UUID.randomUUID());
    }

    private static TableBillItemSummary line() {
        return new TableBillItemSummary(UUID.randomUUID(), "Burger", 1, new BigDecimal("10.00"), new BigDecimal("10.00"));
    }

    private static TableBillResponse bill(EBillStatus status, String remaining, int lines) {
        return new TableBillResponse("B-1", status, BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.TEN,
                BigDecimal.TEN.subtract(new BigDecimal(remaining)), new BigDecimal(remaining), "T1",
                java.util.stream.IntStream.range(0, lines).mapToObj(i -> line()).toList());
    }

    @Test
    void with_no_bill_only_ordering_is_offered() {
        var actions = TableActions.compute(table(ETableStatus.AVAILABLE), TableBillResponse.empty("T1"), List.of(), EVERYTHING);

        assertThat(actions.order()).isTrue();
        assertThat(actions.requestBill()).isFalse();
        assertThat(actions.pay()).isFalse();
        assertThat(actions.comp()).isFalse();
        assertThat(actions.voidItem()).isFalse();
        assertThat(actions.split()).isFalse();
        assertThat(actions.merge()).isFalse();
    }

    @Test
    void an_open_bill_with_items_offers_request_pay_comp_and_void() {
        var actions = TableActions.compute(table(ETableStatus.OCCUPIED), bill(EBillStatus.OPEN, "10.00", 1), List.of(), EVERYTHING);

        assertThat(actions.requestBill()).isTrue();
        assertThat(actions.pay()).isTrue();
        assertThat(actions.comp()).isTrue();
        assertThat(actions.voidItem()).isTrue();
    }

    @Test
    void a_paid_bill_offers_nothing_on_the_bill() {
        var actions = TableActions.compute(table(ETableStatus.AVAILABLE), bill(EBillStatus.PAID, "0.00", 1), List.of(), EVERYTHING);

        assertThat(actions.requestBill()).isFalse();
        assertThat(actions.pay()).isFalse();
        assertThat(actions.comp()).isFalse();
        assertThat(actions.voidItem()).isFalse();
    }

    @Test
    void a_partly_paid_bill_can_still_be_paid_but_not_comped_or_voided() {
        var actions = TableActions.compute(table(ETableStatus.BILLED), bill(EBillStatus.PARTIALLY_PAID, "4.00", 1), List.of(), EVERYTHING);

        assertThat(actions.pay()).isTrue();
        assertThat(actions.comp()).isFalse();
        assertThat(actions.voidItem()).isFalse();
    }

    @Test
    void split_needs_two_lines_and_a_free_table() {
        var free = table(ETableStatus.AVAILABLE);
        var oneLine = TableActions.compute(table(ETableStatus.OCCUPIED), bill(EBillStatus.OPEN, "10.00", 1), List.of(free), EVERYTHING);
        var twoLines = TableActions.compute(table(ETableStatus.OCCUPIED), bill(EBillStatus.OPEN, "10.00", 2), List.of(free), EVERYTHING);
        var noFreeTable = TableActions.compute(table(ETableStatus.OCCUPIED), bill(EBillStatus.OPEN, "10.00", 2),
                List.of(table(ETableStatus.OCCUPIED)), EVERYTHING);

        assertThat(oneLine.split()).isFalse();
        assertThat(twoLines.split()).isTrue();
        assertThat(noFreeTable.split()).isFalse();
    }

    @Test
    void merge_needs_another_table_that_is_in_use() {
        var withBusy = TableActions.compute(table(ETableStatus.OCCUPIED), bill(EBillStatus.OPEN, "10.00", 1),
                List.of(table(ETableStatus.OCCUPIED)), EVERYTHING);
        var onlyFree = TableActions.compute(table(ETableStatus.OCCUPIED), bill(EBillStatus.OPEN, "10.00", 1),
                List.of(table(ETableStatus.AVAILABLE)), EVERYTHING);

        assertThat(withBusy.merge()).isTrue();
        assertThat(onlyFree.merge()).isFalse();
    }

    @Test
    void a_waiter_without_payment_rights_never_sees_pay_or_comp() {
        Set<String> waiter = Set.of(Code.ORDER_PLACE, Code.BILL_VIEW, Code.BILL_REQUEST);
        var actions = TableActions.compute(table(ETableStatus.OCCUPIED), bill(EBillStatus.OPEN, "10.00", 2),
                List.of(table(ETableStatus.AVAILABLE)), waiter::contains);

        assertThat(actions.order()).isTrue();
        assertThat(actions.requestBill()).isTrue();
        assertThat(actions.pay()).isFalse();
        assertThat(actions.comp()).isFalse();
        assertThat(actions.voidItem()).isFalse();
        assertThat(actions.split()).isFalse();
    }

    @Test
    void an_account_with_no_permissions_is_offered_nothing() {
        var actions = TableActions.compute(table(ETableStatus.OCCUPIED), bill(EBillStatus.OPEN, "10.00", 2),
                List.of(table(ETableStatus.AVAILABLE)), NOTHING);

        assertThat(actions).isEqualTo(new TableActions(false, false, false, false, false, false, false));
    }
}

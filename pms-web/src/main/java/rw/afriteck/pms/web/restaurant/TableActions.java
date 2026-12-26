package rw.afriteck.pms.web.restaurant;

import rw.afriteck.pms.restaurant.dtos.TableBillResponse;
import rw.afriteck.pms.restaurant.dtos.TableMasterResponse;
import rw.afriteck.pms.restaurant.enums.EBillStatus;
import rw.afriteck.pms.restaurant.enums.ETableStatus;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.restaurant.security.RestaurantPermissions.Code;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Predicate;

/**
 * Which buttons the table screen offers. Pure logic so it can be unit-tested; it only decides what to SHOW:
 * the services and @PreAuthorize still enforce every rule when the button is pressed.
 */
record TableActions(boolean order, boolean requestBill, boolean pay, boolean comp, boolean voidItem,
                    boolean split, boolean merge, boolean discount) {

    static TableActions compute(TableMasterResponse table, TableBillResponse bill,
                                List<TableMasterResponse> otherTables, Predicate<String> has) {
        EBillStatus status = bill == null ? null : bill.billStatus();
        boolean hasItems = bill != null && bill.tableBillItems() != null && !bill.tableBillItems().isEmpty();
        boolean unpaidOpen = status == EBillStatus.OPEN || status == EBillStatus.BILL_REQUESTED;
        boolean payable = (unpaidOpen || status == EBillStatus.PARTIALLY_PAID)
                && bill.remainingBalance() != null && bill.remainingBalance().compareTo(BigDecimal.ZERO) > 0;
        boolean freeTarget = otherTables.stream().anyMatch(t -> t.tableStatus() == ETableStatus.AVAILABLE);
        boolean busyOther = otherTables.stream().anyMatch(t -> t.tableStatus() != ETableStatus.AVAILABLE);

        return new TableActions(
                has.test(Code.ORDER_PLACE) && table.recordStatus() == ERecordStatus.ACTIVE,
                has.test(Code.BILL_REQUEST) && unpaidOpen && hasItems,
                has.test(Code.BILL_PAY) && payable,
                has.test(Code.BILL_COMP) && unpaidOpen && hasItems,
                has.test(Code.BILL_VOID_ITEM) && unpaidOpen,
                has.test(Code.TABLE_SPLIT_MERGE) && unpaidOpen && hasItems && bill.tableBillItems().size() >= 2 && freeTarget,
                has.test(Code.TABLE_SPLIT_MERGE) && unpaidOpen && busyOther,
                has.test(Code.BILL_DISCOUNT) && unpaidOpen && hasItems);
    }
}

package rw.afriteck.pms.restaurant.service.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rw.afriteck.pms.common.enums.EPayableType;
import rw.afriteck.pms.common.exception.ResourceNotFoundException;
import rw.afriteck.pms.payment.dtos.PaymentRecord;
import rw.afriteck.pms.payment.service.impl.PaymentService;
import rw.afriteck.pms.restaurant.dtos.BillDetailResponse;
import rw.afriteck.pms.restaurant.enums.EBillStatus;
import rw.afriteck.pms.restaurant.enums.ETableBillItemStatus;
import rw.afriteck.pms.restaurant.model.MenuMaster;
import rw.afriteck.pms.restaurant.model.Restaurant;
import rw.afriteck.pms.restaurant.model.TableBill;
import rw.afriteck.pms.restaurant.model.TableBillItem;
import rw.afriteck.pms.restaurant.model.TableMaster;
import rw.afriteck.pms.restaurant.repository.TableBillItemRepo;
import rw.afriteck.pms.restaurant.repository.TableBillRepo;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TableBillServiceImplHistoryTest {

    @Mock TableBillRepo tableBillRepo;
    @Mock TableBillItemRepo tableBillItemRepo;
    @Mock PaymentService paymentService;
    @Mock RestaurantBranchAccess branchAccess;
    @InjectMocks TableBillServiceImpl service;

    private TableBill bill(EBillStatus status, String total) {
        Restaurant r = new Restaurant();
        r.setRestaurantName("Lakeside");
        TableMaster t = new TableMaster();
        t.setId(UUID.randomUUID());
        t.setTableNumber("T4");
        t.setRestaurant(r);
        TableBill b = new TableBill();
        b.setId(UUID.randomUUID());
        b.setBillNo("LKS-000007");
        b.setBillStatus(status);
        b.setSubtotal(new BigDecimal(total));
        b.setTaxAmount(BigDecimal.ZERO);
        b.setDiscountAmount(BigDecimal.ZERO);
        b.setTotalAmount(new BigDecimal(total));
        b.setTableMaster(t);
        return b;
    }

    private TableBillItem line(String name, String total, ETableBillItemStatus status, String voidReason) {
        MenuMaster m = new MenuMaster();
        m.setMenuItemName(name);
        TableBillItem i = new TableBillItem();
        i.setId(UUID.randomUUID());
        i.setMenuMaster(m);
        i.setTransactionQuantity(2);
        i.setUnitPriceAtOrderTime(new BigDecimal(total));
        i.setLineTotal(new BigDecimal(total));
        i.setStatus(status);
        i.setVoidReason(voidReason);
        return i;
    }

    @Test
    void anOpenBillShowsWhatIsStillToPayAndKeepsVoidedLinesVisible() {
        TableBill b = bill(EBillStatus.PARTIALLY_PAID, "10000.00");
        when(tableBillRepo.findById(b.getId())).thenReturn(Optional.of(b));
        when(paymentService.sumPaidAmount(b.getId(), EPayableType.TABLE_BILL)).thenReturn(new BigDecimal("4000.00"));
        when(paymentService.listPayments(b.getId(), EPayableType.TABLE_BILL)).thenReturn(List.<PaymentRecord>of());
        when(tableBillItemRepo.findByTableBillIdOrderByCreatedAtAsc(b.getId())).thenReturn(List.of(
                line("Soda", "2000.00", ETableBillItemStatus.ACTIVE, null),
                line("Beer", "3000.00", ETableBillItemStatus.VOIDED, "Wrong order")));

        BillDetailResponse d = service.getBillDetail(b.getId());

        assertThat(d.remainingBalance()).isEqualByComparingTo("6000.00");
        assertThat(d.items()).hasSize(2);
        assertThat(d.items().get(1).voided()).isTrue();
        assertThat(d.items().get(1).voidReason()).isEqualTo("Wrong order");
        verify(branchAccess).require(b);
    }

    @Test
    void aClosedBillHasNothingLeftToPayWhateverTheStatus() {
        for (EBillStatus status : List.of(EBillStatus.PAID, EBillStatus.COMPED, EBillStatus.CANCELLED, EBillStatus.ON_CREDIT)) {
            TableBill b = bill(status, "5000.00");
            when(tableBillRepo.findById(b.getId())).thenReturn(Optional.of(b));
            when(paymentService.sumPaidAmount(b.getId(), EPayableType.TABLE_BILL)).thenReturn(BigDecimal.ZERO);

            assertThat(service.getBillDetail(b.getId()).remainingBalance()).as(status.name()).isEqualByComparingTo("0");
        }
    }

    @Test
    void aMergedBillNamesTheBillItWentInto() {
        TableBill source = bill(EBillStatus.CANCELLED, "0.00");
        TableBill target = bill(EBillStatus.OPEN, "9000.00");
        target.setBillNo("LKS-000009");
        source.setMergedIntoBillId(target.getId());
        when(tableBillRepo.findById(source.getId())).thenReturn(Optional.of(source));
        when(tableBillRepo.findById(target.getId())).thenReturn(Optional.of(target));
        when(paymentService.sumPaidAmount(source.getId(), EPayableType.TABLE_BILL)).thenReturn(BigDecimal.ZERO);

        BillDetailResponse d = service.getBillDetail(source.getId());

        assertThat(d.mergedIntoBillNo()).isEqualTo("LKS-000009");
        assertThat(d.splitFromBillNo()).isNull();
    }

    @Test
    void anUnknownBillIsNotFound() {
        UUID id = UUID.randomUUID();
        when(tableBillRepo.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getBillDetail(id)).isInstanceOf(ResourceNotFoundException.class);
    }
}

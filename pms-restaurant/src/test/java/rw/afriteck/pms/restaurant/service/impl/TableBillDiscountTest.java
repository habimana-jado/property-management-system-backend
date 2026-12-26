package rw.afriteck.pms.restaurant.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rw.afriteck.pms.common.discount.ApplyDiscountRequest;
import rw.afriteck.pms.common.discount.DiscountInfo;
import rw.afriteck.pms.common.discount.EDiscountType;
import rw.afriteck.pms.common.enums.EPayableType;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.security.CurrentUserService;
import rw.afriteck.pms.payment.service.impl.PaymentService;
import rw.afriteck.pms.restaurant.enums.EBillStatus;
import rw.afriteck.pms.restaurant.model.TableBill;
import rw.afriteck.pms.restaurant.repository.TableBillRepo;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TableBillDiscountTest {

    @Mock TableBillRepo tableBillRepo;
    @Mock PaymentService paymentService;
    @Mock RestaurantBranchAccess branchAccess;
    @Mock CurrentUserService currentUserService;
    @InjectMocks TableBillServiceImpl service;

    private TableBill bill;

    @BeforeEach
    void setUp() {
        bill = new TableBill();
        bill.setId(UUID.randomUUID());
        bill.setBillStatus(EBillStatus.OPEN);
        bill.setSubtotal(new BigDecimal("10000.00"));
        bill.setTaxAmount(BigDecimal.ZERO);
        bill.setDiscountAmount(BigDecimal.ZERO);
        bill.setTotalAmount(new BigDecimal("10000.00"));
        when(tableBillRepo.findByIdForUpdate(bill.getId())).thenReturn(Optional.of(bill));
        lenient().when(paymentService.sumPaidAmount(bill.getId(), EPayableType.TABLE_BILL)).thenReturn(BigDecimal.ZERO);
        lenient().when(currentUserService.requireCurrentUserId()).thenReturn(UUID.randomUUID());
    }

    @Test
    void a_percentage_discount_reduces_the_total_and_records_who_and_why() {
        DiscountInfo info = service.applyDiscount(bill.getId(),
                new ApplyDiscountRequest(EDiscountType.PERCENT, new BigDecimal("10"), "Regular customer"));

        assertThat(bill.getDiscountAmount()).isEqualByComparingTo("1000.00");
        assertThat(bill.getTotalAmount()).isEqualByComparingTo("9000.00");
        assertThat(bill.getDiscountReason()).isEqualTo("Regular customer");
        assertThat(bill.getDiscountedByUserId()).isNotNull();
        assertThat(info.type()).isEqualTo(EDiscountType.PERCENT);
    }

    @Test
    void a_new_discount_replaces_the_old_one() {
        service.applyDiscount(bill.getId(), new ApplyDiscountRequest(EDiscountType.PERCENT, new BigDecimal("10"), "A"));
        service.applyDiscount(bill.getId(), new ApplyDiscountRequest(EDiscountType.AMOUNT, new BigDecimal("2500"), "B"));

        assertThat(bill.getDiscountType()).isEqualTo(EDiscountType.AMOUNT);
        assertThat(bill.getTotalAmount()).isEqualByComparingTo("7500.00");
    }

    @Test
    void a_discount_is_refused_once_a_payment_exists() {
        when(paymentService.sumPaidAmount(bill.getId(), EPayableType.TABLE_BILL)).thenReturn(new BigDecimal("1000.00"));

        assertThatThrownBy(() -> service.applyDiscount(bill.getId(),
                new ApplyDiscountRequest(EDiscountType.PERCENT, new BigDecimal("10"), "Late")))
                .isInstanceOf(BusinessRuleViolationException.class).hasMessageContaining("payment");
        assertThat(bill.getDiscountType()).isNull();
    }

    @Test
    void only_open_or_requested_bills_can_be_discounted() {
        bill.setBillStatus(EBillStatus.PAID);

        assertThatThrownBy(() -> service.applyDiscount(bill.getId(),
                new ApplyDiscountRequest(EDiscountType.PERCENT, new BigDecimal("10"), "x")))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void a_discount_that_takes_the_whole_bill_is_refused_and_pointed_to_comp() {
        assertThatThrownBy(() -> service.applyDiscount(bill.getId(),
                new ApplyDiscountRequest(EDiscountType.AMOUNT, new BigDecimal("10000"), "Gift")))
                .isInstanceOf(BusinessRuleViolationException.class).hasMessageContaining("Comp");
    }

    @Test
    void removing_the_discount_restores_the_total() {
        service.applyDiscount(bill.getId(), new ApplyDiscountRequest(EDiscountType.PERCENT, new BigDecimal("10"), "A"));

        DiscountInfo info = service.removeDiscount(bill.getId());

        assertThat(info.type()).isNull();
        assertThat(bill.getDiscountAmount()).isEqualByComparingTo("0.00");
        assertThat(bill.getTotalAmount()).isEqualByComparingTo("10000.00");
    }
}

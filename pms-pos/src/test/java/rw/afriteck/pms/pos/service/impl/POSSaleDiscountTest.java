package rw.afriteck.pms.pos.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rw.afriteck.pms.common.discount.ApplyDiscountRequest;
import rw.afriteck.pms.common.discount.EDiscountType;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.security.CurrentUserService;
import rw.afriteck.pms.pos.enums.ERegisterSessionStatus;
import rw.afriteck.pms.pos.enums.ESaleStatus;
import rw.afriteck.pms.pos.mapper.POSSaleMapper;
import rw.afriteck.pms.pos.model.POSRegisterSession;
import rw.afriteck.pms.pos.model.POSSale;
import rw.afriteck.pms.pos.model.POSSaleItem;
import rw.afriteck.pms.pos.repository.POSSaleItemRepository;
import rw.afriteck.pms.pos.repository.POSSaleRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class POSSaleDiscountTest {

    @Mock POSSaleRepository saleRepo;
    @Mock POSSaleItemRepository saleItemRepo;
    @Mock CurrentUserService currentUserService;
    @Mock PosBranchAccess branchAccess;
    @Mock POSSaleMapper mapper;                   // returns null: these tests look at the entity, not the response
    @InjectMocks POSSaleServiceImpl service;

    private POSSale sale;

    private static POSSaleItem item(String lineTotal) {
        POSSaleItem i = new POSSaleItem();
        i.setLineTotal(new BigDecimal(lineTotal));
        return i;
    }

    @BeforeEach
    void setUp() {
        POSRegisterSession session = new POSRegisterSession();
        session.setStatus(ERegisterSessionStatus.OPEN);
        sale = new POSSale();
        sale.setId(UUID.randomUUID());
        sale.setHotelBranchId(UUID.randomUUID());
        sale.setStatus(ESaleStatus.DRAFT);
        sale.setRegisterSession(session);
        sale.setSubtotal(new BigDecimal("10000.00"));
        sale.setTaxTotal(BigDecimal.ZERO);
        sale.setGrandTotal(new BigDecimal("10000.00"));
        when(saleRepo.findById(sale.getId())).thenReturn(Optional.of(sale));
        lenient().when(saleItemRepo.findBySaleId(sale.getId())).thenReturn(List.of(item("6000.00"), item("4000.00")));
        lenient().when(currentUserService.requireCurrentUserId()).thenReturn(UUID.randomUUID());
    }

    @Test
    void a_percentage_discount_lowers_the_grand_total_and_is_recorded() {
        service.applyDiscount(sale.getId(), new ApplyDiscountRequest(EDiscountType.PERCENT, new BigDecimal("20"), "Staff"));

        assertThat(sale.getDiscountTotal()).isEqualByComparingTo("2000.00");
        assertThat(sale.getGrandTotal()).isEqualByComparingTo("8000.00");
        assertThat(sale.getDiscountReason()).isEqualTo("Staff");
        assertThat(sale.getDiscountedByUserId()).isNotNull();
    }

    @Test
    void removing_the_discount_restores_the_total() {
        service.applyDiscount(sale.getId(), new ApplyDiscountRequest(EDiscountType.AMOUNT, new BigDecimal("1500"), "Promo"));

        service.removeDiscount(sale.getId());

        assertThat(sale.getDiscountType()).isNull();
        assertThat(sale.getDiscountTotal()).isEqualByComparingTo("0.00");
        assertThat(sale.getGrandTotal()).isEqualByComparingTo("10000.00");
    }

    @Test
    void a_discount_without_a_reason_is_refused() {
        assertThatThrownBy(() -> service.applyDiscount(sale.getId(),
                new ApplyDiscountRequest(EDiscountType.PERCENT, new BigDecimal("10"), " ")))
                .isInstanceOf(BusinessRuleViolationException.class);
        assertThat(sale.getDiscountType()).isNull();
    }

    @Test
    void a_sale_that_is_no_longer_a_draft_cannot_be_discounted() {
        sale.setStatus(ESaleStatus.HELD);

        assertThatThrownBy(() -> service.applyDiscount(sale.getId(),
                new ApplyDiscountRequest(EDiscountType.PERCENT, new BigDecimal("10"), "x")))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void a_percentage_follows_the_cart_when_items_change() {
        service.applyDiscount(sale.getId(), new ApplyDiscountRequest(EDiscountType.PERCENT, new BigDecimal("10"), "Promo"));
        // the cart shrinks to 5000: the same 10% now comes to 500
        when(saleItemRepo.findBySaleId(sale.getId())).thenReturn(List.of(item("5000.00")));

        service.removeDiscount(sale.getId());               // recalculates through the same path
        service.applyDiscount(sale.getId(), new ApplyDiscountRequest(EDiscountType.PERCENT, new BigDecimal("10"), "Promo"));

        assertThat(sale.getDiscountTotal()).isEqualByComparingTo("500.00");
        assertThat(sale.getGrandTotal()).isEqualByComparingTo("4500.00");
    }
}

package rw.afriteck.pms.pos.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rw.afriteck.pms.common.enums.EPayableType;
import rw.afriteck.pms.common.enums.EPaymentMethod;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.security.CurrentUserService;
import rw.afriteck.pms.payment.repository.PaymentRepo;
import rw.afriteck.pms.pos.dtos.CloseRegisterSessionRequest;
import rw.afriteck.pms.pos.dtos.OpenRegisterSessionRequest;
import rw.afriteck.pms.pos.enums.ERegisterSessionStatus;
import rw.afriteck.pms.pos.enums.ESaleStatus;
import rw.afriteck.pms.pos.mapper.POSRegisterSessionMapper;
import rw.afriteck.pms.pos.model.POSRegisterSession;
import rw.afriteck.pms.pos.model.POSSale;
import rw.afriteck.pms.pos.model.POSTerminal;
import rw.afriteck.pms.pos.repository.POSRegisterSessionRepository;
import rw.afriteck.pms.pos.repository.POSSaleRepository;
import rw.afriteck.pms.pos.repository.POSTerminalRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class POSRegisterSessionRulesTest {

    @Mock POSRegisterSessionRepository sessionRepo;
    @Mock POSTerminalRepository terminalRepo;
    @Mock POSSaleRepository saleRepo;
    @Mock PaymentRepo paymentRepo;
    @Mock POSRegisterSessionMapper mapper;
    @Mock CurrentUserService currentUserService;
    @Mock PosBranchAccess branchAccess;
    @InjectMocks POSRegisterSessionServiceImpl service;

    private static final List<ESaleStatus> IN_PROGRESS = List.of(ESaleStatus.DRAFT, ESaleStatus.HELD);
    private static final List<ESaleStatus> ON_CREDIT = List.of(ESaleStatus.ON_CREDIT);

    private final UUID branchId = UUID.randomUUID();
    private POSRegisterSession session;

    @BeforeEach
    void setUp() {
        session = new POSRegisterSession();
        session.setId(UUID.randomUUID());
        session.setHotelBranchId(branchId);
        session.setOpeningCash(new BigDecimal("1000.00"));
        session.setStatus(ERegisterSessionStatus.OPEN);
    }

    private POSSale sale(ESaleStatus status, String total) {
        POSSale s = new POSSale();
        s.setStatus(status);
        s.setGrandTotal(new BigDecimal(total));
        return s;
    }

    @Test
    void a_register_cannot_be_closed_while_a_sale_is_held() {
        when(sessionRepo.findById(session.getId())).thenReturn(Optional.of(session));
        when(saleRepo.findByRegisterSessionIdAndStatusInOrderByCreatedAtAsc(any(), eq(IN_PROGRESS)))
                .thenReturn(List.of(sale(ESaleStatus.HELD, "0.00")));

        assertThatThrownBy(() -> service.close(session.getId(), new CloseRegisterSessionRequest(new BigDecimal("1000.00"))))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("held");
        assertThat(session.getStatus()).isEqualTo(ERegisterSessionStatus.OPEN);
    }

    @Test
    void a_register_cannot_be_closed_while_a_draft_has_items() {
        when(sessionRepo.findById(session.getId())).thenReturn(Optional.of(session));
        when(saleRepo.findByRegisterSessionIdAndStatusInOrderByCreatedAtAsc(any(), eq(IN_PROGRESS)))
                .thenReturn(List.of(sale(ESaleStatus.DRAFT, "1500.00")));

        assertThatThrownBy(() -> service.close(session.getId(), new CloseRegisterSessionRequest(BigDecimal.ZERO)))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void closing_cancels_the_empty_drafts_left_on_the_screen() {
        POSSale empty = sale(ESaleStatus.DRAFT, "0.00");
        when(sessionRepo.findById(session.getId())).thenReturn(Optional.of(session));
        when(saleRepo.findByRegisterSessionIdAndStatusInOrderByCreatedAtAsc(any(), eq(IN_PROGRESS))).thenReturn(List.of(empty));
        when(saleRepo.findByRegisterSessionIdAndStatusInOrderByCreatedAtAsc(any(), eq(ON_CREDIT))).thenReturn(List.of());

        service.close(session.getId(), new CloseRegisterSessionRequest(new BigDecimal("1000.00")));

        assertThat(empty.getStatus()).isEqualTo(ESaleStatus.CANCELLED);
        assertThat(session.getStatus()).isEqualTo(ERegisterSessionStatus.CLOSED);
        assertThat(session.getVariance()).isEqualByComparingTo("0.00");
    }

    private void stubPaid(List<UUID> ids, EPaymentMethod method, String amount) {
        when(paymentRepo.sumAmountByPayableIdsAndTypeAndMethod(ids, EPayableType.POS_SALE, method)).thenReturn(new BigDecimal(amount));
    }

    @Test
    void card_and_mobile_money_are_reconciled_against_what_the_cashier_declares() {
        UUID saleId = UUID.randomUUID();
        List<UUID> ids = List.of(saleId);
        when(sessionRepo.findById(session.getId())).thenReturn(Optional.of(session));
        when(saleRepo.findIdsByRegisterSessionId(session.getId())).thenReturn(ids);
        stubPaid(ids, EPaymentMethod.CASH, "4000.00");
        stubPaid(ids, EPaymentMethod.CARD, "2500.00");
        stubPaid(ids, EPaymentMethod.MOBILE_MONEY, "1500.00");

        service.close(session.getId(), new CloseRegisterSessionRequest(
                new BigDecimal("5000.00"), new BigDecimal("2400.00"), new BigDecimal("1500.00")));

        assertThat(session.getExpectedClosingCash()).isEqualByComparingTo("5000.00");   // 1000 float + 4000 cash
        assertThat(session.getVariance()).isEqualByComparingTo("0.00");
        assertThat(session.getExpectedCard()).isEqualByComparingTo("2500.00");
        assertThat(session.getCardVariance()).isEqualByComparingTo("-100.00");
        assertThat(session.getMobileMoneyVariance()).isEqualByComparingTo("0.00");
    }

    @Test
    void a_method_the_cashier_did_not_declare_is_stored_without_a_variance() {
        UUID saleId = UUID.randomUUID();
        List<UUID> ids = List.of(saleId);
        when(sessionRepo.findById(session.getId())).thenReturn(Optional.of(session));
        when(saleRepo.findIdsByRegisterSessionId(session.getId())).thenReturn(ids);
        stubPaid(ids, EPaymentMethod.CASH, "0.00");
        stubPaid(ids, EPaymentMethod.CARD, "900.00");
        stubPaid(ids, EPaymentMethod.MOBILE_MONEY, "0.00");

        service.close(session.getId(), new CloseRegisterSessionRequest(new BigDecimal("1000.00")));

        assertThat(session.getExpectedCard()).isEqualByComparingTo("900.00");
        assertThat(session.getDeclaredCard()).isNull();
        assertThat(session.getCardVariance()).isNull();
    }

    @Test
    void credit_sold_is_the_sale_totals_minus_what_was_paid_up_front() {
        POSSale credit = sale(ESaleStatus.ON_CREDIT, "3000.00");
        credit.setId(UUID.randomUUID());
        List<UUID> all = List.of(credit.getId());
        when(sessionRepo.findById(session.getId())).thenReturn(Optional.of(session));
        when(saleRepo.findIdsByRegisterSessionId(session.getId())).thenReturn(all);
        when(saleRepo.findByRegisterSessionIdAndStatusInOrderByCreatedAtAsc(any(), eq(IN_PROGRESS))).thenReturn(List.of());
        when(saleRepo.findByRegisterSessionIdAndStatusInOrderByCreatedAtAsc(any(), eq(ON_CREDIT))).thenReturn(List.of(credit));
        stubPaid(all, EPaymentMethod.CASH, "500.00");          // 500 paid in cash at the till on the credit sale
        stubPaid(all, EPaymentMethod.CARD, "0.00");
        stubPaid(all, EPaymentMethod.MOBILE_MONEY, "0.00");

        service.close(session.getId(), new CloseRegisterSessionRequest(
                new BigDecimal("1500.00"), BigDecimal.ZERO, BigDecimal.ZERO));

        assertThat(session.getCreditSalesTotal()).isEqualByComparingTo("2500.00");
        assertThat(session.getVariance()).isEqualByComparingTo("0.00");     // 1000 float + 500 cash
    }

    @Test
    void an_inactive_terminal_cannot_be_opened() {
        POSTerminal terminal = new POSTerminal();
        terminal.setId(UUID.randomUUID());
        terminal.setHotelBranchId(branchId);
        terminal.setCode("TILL-9");
        terminal.setStatus(ERecordStatus.INACTIVE);
        when(terminalRepo.findById(terminal.getId())).thenReturn(Optional.of(terminal));
        when(currentUserService.requireCurrentHotelBranchId()).thenReturn(branchId);

        assertThatThrownBy(() -> service.open(new OpenRegisterSessionRequest(terminal.getId(), BigDecimal.ZERO)))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("TILL-9");
    }
}

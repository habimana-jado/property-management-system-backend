package rw.afriteck.pms.pos.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
        when(saleRepo.findByRegisterSessionIdAndStatusInOrderByCreatedAtAsc(any(), any()))
                .thenReturn(List.of(sale(ESaleStatus.HELD, "0.00")));

        assertThatThrownBy(() -> service.close(session.getId(), new CloseRegisterSessionRequest(new BigDecimal("1000.00"))))
                .isInstanceOf(BusinessRuleViolationException.class)
                .hasMessageContaining("held");
        assertThat(session.getStatus()).isEqualTo(ERegisterSessionStatus.OPEN);
    }

    @Test
    void a_register_cannot_be_closed_while_a_draft_has_items() {
        when(sessionRepo.findById(session.getId())).thenReturn(Optional.of(session));
        when(saleRepo.findByRegisterSessionIdAndStatusInOrderByCreatedAtAsc(any(), any()))
                .thenReturn(List.of(sale(ESaleStatus.DRAFT, "1500.00")));

        assertThatThrownBy(() -> service.close(session.getId(), new CloseRegisterSessionRequest(BigDecimal.ZERO)))
                .isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void closing_cancels_the_empty_drafts_left_on_the_screen() {
        POSSale empty = sale(ESaleStatus.DRAFT, "0.00");
        when(sessionRepo.findById(session.getId())).thenReturn(Optional.of(session));
        when(saleRepo.findByRegisterSessionIdAndStatusInOrderByCreatedAtAsc(any(), any())).thenReturn(List.of(empty));

        service.close(session.getId(), new CloseRegisterSessionRequest(new BigDecimal("1000.00")));

        assertThat(empty.getStatus()).isEqualTo(ESaleStatus.CANCELLED);
        assertThat(session.getStatus()).isEqualTo(ERegisterSessionStatus.CLOSED);
        assertThat(session.getVariance()).isEqualByComparingTo("0.00");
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

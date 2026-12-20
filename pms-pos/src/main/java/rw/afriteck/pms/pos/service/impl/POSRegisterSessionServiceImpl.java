package rw.afriteck.pms.pos.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.afriteck.pms.common.enums.EPayableType;
import rw.afriteck.pms.common.enums.EPaymentMethod;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.exception.ForbiddenException;
import rw.afriteck.pms.common.exception.ResourceNotFoundException;
import rw.afriteck.pms.common.security.CurrentUserService;
import rw.afriteck.pms.payment.repository.PaymentRepo;
import rw.afriteck.pms.pos.dtos.CloseRegisterSessionRequest;
import rw.afriteck.pms.pos.dtos.OpenRegisterSessionRequest;
import rw.afriteck.pms.pos.dtos.POSRegisterSessionResponse;
import rw.afriteck.pms.pos.enums.ERegisterSessionStatus;
import rw.afriteck.pms.pos.enums.ESaleStatus;
import rw.afriteck.pms.pos.mapper.POSRegisterSessionMapper;
import rw.afriteck.pms.pos.model.POSRegisterSession;
import rw.afriteck.pms.pos.model.POSSale;
import rw.afriteck.pms.pos.model.POSTerminal;
import rw.afriteck.pms.pos.repository.POSRegisterSessionRepository;
import rw.afriteck.pms.pos.repository.POSSaleRepository;
import rw.afriteck.pms.pos.repository.POSTerminalRepository;
import rw.afriteck.pms.pos.service.POSRegisterSessionService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class POSRegisterSessionServiceImpl implements POSRegisterSessionService {

    private final POSRegisterSessionRepository sessionRepo;
    private final POSTerminalRepository terminalRepo;
    private final POSSaleRepository saleRepo;
    private final PaymentRepo paymentRepo;
    private final POSRegisterSessionMapper mapper;
    private final CurrentUserService currentUserService;
    private final PosBranchAccess branchAccess;

    @Override
    @Transactional
    public POSRegisterSessionResponse open(OpenRegisterSessionRequest request) {
        POSTerminal terminal = terminalRepo.findById(request.terminalId())
                .orElseThrow(() -> new ResourceNotFoundException("POSTerminal", request.terminalId()));

        UUID currentBranchId = currentUserService.requireCurrentHotelBranchId();
        if (!terminal.getHotelBranchId().equals(currentBranchId)) {
            throw new ForbiddenException("TERMINAL_BRANCH_MISMATCH",
                    "Terminal " + terminal.getId() + " does not belong to your branch");
        }

        if (terminal.getStatus() != ERecordStatus.ACTIVE) {
            throw new BusinessRuleViolationException("TERMINAL_INACTIVE",
                    "Terminal " + terminal.getCode() + " is not active");
        }

        if (sessionRepo.existsByTerminalIdAndStatus(terminal.getId(), ERegisterSessionStatus.OPEN)) {
            throw new BusinessRuleViolationException("SESSION_ALREADY_OPEN",
                    "An open register session already exists for terminal " + terminal.getId());
        }

        POSRegisterSession entity = new POSRegisterSession();
        entity.setTerminal(terminal);
        entity.setHotelBranchId(terminal.getHotelBranchId());
        entity.setCashierId(currentUserService.requireCurrentStaffId());
        entity.setOpeningCash(request.openingCash());
        entity.setStatus(ERegisterSessionStatus.OPEN);

        sessionRepo.save(entity);
        return mapper.toResponse(entity);
    }

    @Override
    @Transactional
    public POSRegisterSessionResponse close(UUID id, CloseRegisterSessionRequest request) {
        POSRegisterSession entity = getOrThrow(id);

        if (entity.getStatus() != ERegisterSessionStatus.OPEN) {
            throw new BusinessRuleViolationException("SESSION_NOT_OPEN",
                    "Register session " + id + " is not open");
        }

        // Fetch before mutating: an unfinished sale cannot be completed once the drawer is closed.
        List<POSSale> unfinished = saleRepo.findByRegisterSessionIdAndStatusInOrderByCreatedAtAsc(
                entity.getId(), List.of(ESaleStatus.DRAFT, ESaleStatus.HELD));
        boolean blocking = unfinished.stream()
                .anyMatch(s -> s.getStatus() == ESaleStatus.HELD || s.getGrandTotal().signum() > 0);
        if (blocking) {
            throw new BusinessRuleViolationException("OPEN_SALES_EXIST",
                    "Finish or cancel the held and unpaid sales of this session before closing it");
        }
        // Everything is read before anything is changed.
        List<UUID> saleIds = saleRepo.findIdsByRegisterSessionId(entity.getId());
        List<POSSale> onCredit = saleRepo.findByRegisterSessionIdAndStatusInOrderByCreatedAtAsc(
                entity.getId(), List.of(ESaleStatus.ON_CREDIT));
        List<UUID> creditIds = onCredit.stream().map(POSSale::getId).toList();

        BigDecimal expectedCash = entity.getOpeningCash().add(paid(saleIds, EPaymentMethod.CASH));
        BigDecimal expectedCard = paid(saleIds, EPaymentMethod.CARD);
        BigDecimal expectedMobileMoney = paid(saleIds, EPaymentMethod.MOBILE_MONEY);

        // What was sold on credit and not paid at the till: the sale totals minus any up-front payments on those sales.
        BigDecimal creditSold = onCredit.stream().map(POSSale::getGrandTotal).reduce(BigDecimal.ZERO, BigDecimal::add)
                .subtract(paid(creditIds, EPaymentMethod.CASH))
                .subtract(paid(creditIds, EPaymentMethod.CARD))
                .subtract(paid(creditIds, EPaymentMethod.MOBILE_MONEY));

        unfinished.forEach(s -> s.setStatus(ESaleStatus.CANCELLED));   // empty drafts left on the screen

        entity.setExpectedClosingCash(expectedCash);
        entity.setActualClosingCash(request.actualClosingCash());
        entity.setVariance(request.actualClosingCash().subtract(expectedCash));

        entity.setExpectedCard(expectedCard);
        entity.setDeclaredCard(request.declaredCard());
        entity.setCardVariance(difference(request.declaredCard(), expectedCard));

        entity.setExpectedMobileMoney(expectedMobileMoney);
        entity.setDeclaredMobileMoney(request.declaredMobileMoney());
        entity.setMobileMoneyVariance(difference(request.declaredMobileMoney(), expectedMobileMoney));

        entity.setCreditSalesTotal(creditSold);
        entity.setStatus(ERegisterSessionStatus.CLOSED);
        entity.setClosedAt(LocalDateTime.now());

        return mapper.toResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public POSRegisterSessionResponse findById(UUID id) {
        return mapper.toResponse(getOrThrow(id));
    }

    @Override
    @Transactional(readOnly = true)
    public POSRegisterSessionResponse getActiveSession(UUID terminalId) {
        POSRegisterSession entity = sessionRepo.findByTerminalIdAndStatus(terminalId, ERegisterSessionStatus.OPEN)
                .orElseThrow(() -> new ResourceNotFoundException("Active POSRegisterSession", terminalId));
        branchAccess.require(entity.getHotelBranchId());

        return mapper.toResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<POSRegisterSessionResponse> findActiveSession(UUID terminalId) {
        return sessionRepo.findByTerminalIdAndStatus(terminalId, ERegisterSessionStatus.OPEN)
                .map(entity -> {
                    branchAccess.require(entity.getHotelBranchId());
                    return mapper.toResponse(entity);
                });
    }

    @Override
    @Transactional(readOnly = true)
    public Page<POSRegisterSessionResponse> findByBranch(UUID hotelBranchId, ERegisterSessionStatus status, Pageable pageable) {
        branchAccess.require(hotelBranchId);
        Page<POSRegisterSession> page = status == null
                ? sessionRepo.findByHotelBranchId(hotelBranchId, pageable)
                : sessionRepo.findByHotelBranchIdAndStatus(hotelBranchId, status, pageable);
        return page.map(mapper::toResponse);
    }

    /** Completed payments of one method on the given sales of this shift. */
    private BigDecimal paid(List<UUID> saleIds, EPaymentMethod method) {
        if (saleIds.isEmpty()) {
            return BigDecimal.ZERO;
        }
        BigDecimal sum = paymentRepo.sumAmountByPayableIdsAndTypeAndMethod(saleIds, EPayableType.POS_SALE, method);
        return sum == null ? BigDecimal.ZERO : sum;
    }

    /** declared - expected; null when the cashier declared nothing for that method. */
    private static BigDecimal difference(BigDecimal declared, BigDecimal expected) {
        return declared == null ? null : declared.subtract(expected);
    }

    private POSRegisterSession getOrThrow(UUID id) {
        POSRegisterSession session = sessionRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("POSRegisterSession", id));
        branchAccess.require(session.getHotelBranchId());
        return session;
    }
}

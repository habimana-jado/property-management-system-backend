package rw.afriteck.pms.web.pos;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.pos.dtos.POSRegisterSessionResponse;
import rw.afriteck.pms.pos.dtos.POSSalePaymentsResponse;
import rw.afriteck.pms.pos.dtos.POSSaleSummaryResponse;
import rw.afriteck.pms.pos.dtos.POSTerminalResponse;
import rw.afriteck.pms.pos.enums.ERegisterSessionStatus;
import rw.afriteck.pms.pos.enums.ESaleStatus;
import rw.afriteck.pms.pos.security.PosPermissions;
import rw.afriteck.pms.pos.service.POSRegisterSessionService;
import rw.afriteck.pms.pos.service.POSSaleService;
import rw.afriteck.pms.pos.service.POSTerminalService;
import rw.afriteck.pms.web.support.PageView;
import rw.afriteck.pms.web.support.UiUser;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Shifts (register sessions): the list with cash variances, and one shift with its sales and totals. */
@Controller
@RequiredArgsConstructor
class SessionController {

    private static final int PAGE_SIZE = 20;
    private static final int SALES_ON_DETAIL = 200;

    private final PosScope scope;
    private final POSRegisterSessionService sessions;
    private final POSTerminalService terminals;
    private final POSSaleService sales;
    private final StaffNames staffNames;
    private final UiUser uiUser;

    /** Totals of the sales of one shift; sales still in progress or cancelled are not revenue. */
    record Totals(int completedCount, BigDecimal completedTotal, int creditCount, BigDecimal creditTotal,
                  int cancelledCount, int openCount) {}

    @GetMapping("/pos/sessions")
    @PreAuthorize(PosPermissions.Has.SESSION_VIEW)
    String list(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                @RequestParam(required = false) ERegisterSessionStatus status,
                @RequestParam(defaultValue = "0") int page, Model model) {
        PosScope.Scope s = scope.resolve(me, branchId);
        model.addAttribute("scope", s);
        model.addAttribute("statuses", ERegisterSessionStatus.values());
        model.addAttribute("status", status);

        Page<POSRegisterSessionResponse> result = s.branch() == null ? Page.empty()
                : sessions.findByBranch(s.branchId(), status,
                PageRequest.of(Math.max(0, page), PAGE_SIZE, Sort.by(Sort.Direction.DESC, "openedAt")));
        model.addAttribute("page", PageView.of(result, r -> r));
        model.addAttribute("names", s.branch() == null ? Map.of() : staffNames.forBranch(s.branchId()));
        model.addAttribute("terminalCodes", s.branch() == null ? Map.of() : terminalCodes(s.branchId()));
        return "pos/sessions";
    }

    @GetMapping("/pos/sessions/{sessionId}")
    @PreAuthorize(PosPermissions.Has.SESSION_VIEW)
    String detail(@PathVariable UUID sessionId, Model model) {
        POSRegisterSessionResponse session = sessions.findById(sessionId);      // branch-checked
        POSTerminalResponse terminal = terminals.findById(session.terminalId());
        boolean canSeeSales = uiUser.has(PosPermissions.Code.SALE_VIEW);

        model.addAttribute("shift", session);
        model.addAttribute("terminal", terminal);
        model.addAttribute("cashierName", staffNames.forBranch(session.hotelBranchId()).getOrDefault(session.cashierId(), "-"));
        model.addAttribute("canSeeSales", canSeeSales);
        model.addAttribute("canClose", uiUser.has(PosPermissions.Code.SESSION_MANAGE)
                && session.status() == ERegisterSessionStatus.OPEN);

        List<POSSaleSummaryResponse> rows = canSeeSales
                ? sales.search(session.hotelBranchId(), null, sessionId, null, null,
                PageRequest.of(0, SALES_ON_DETAIL, Sort.by(Sort.Direction.DESC, "createdAt"))).getContent()
                : List.of();
        Map<UUID, POSSalePaymentsResponse> payments = rows.isEmpty() ? Map.of()
                : sales.paymentsOf(rows.stream().map(POSSaleSummaryResponse::id).toList());
        model.addAttribute("rows", rows);
        model.addAttribute("totals", totals(rows));
        model.addAttribute("payments", payments);
        model.addAttribute("collected", collected(payments.values()));
        return "pos/session";
    }

    /** What the shift's sales brought in by method, plus what was put on credit. */
    record Collected(BigDecimal cash, BigDecimal card, BigDecimal mobileMoney, BigDecimal credit) {}

    static Collected collected(java.util.Collection<POSSalePaymentsResponse> payments) {
        BigDecimal cash = BigDecimal.ZERO, card = BigDecimal.ZERO, momo = BigDecimal.ZERO, credit = BigDecimal.ZERO;
        for (POSSalePaymentsResponse p : payments) {
            credit = credit.add(p.onCredit());
            for (var line : p.lines()) {
                switch (line.method()) {
                    case CASH -> cash = cash.add(line.amount());
                    case CARD -> card = card.add(line.amount());
                    case MOBILE_MONEY -> momo = momo.add(line.amount());
                }
            }
        }
        return new Collected(cash, card, momo, credit);
    }

    static Totals totals(List<POSSaleSummaryResponse> rows) {
        int done = 0, credit = 0, cancelled = 0, open = 0;
        BigDecimal doneTotal = BigDecimal.ZERO, creditTotal = BigDecimal.ZERO;
        for (POSSaleSummaryResponse r : rows) {
            ESaleStatus st = r.status();
            switch (st) {
                case COMPLETED, PARTIALLY_REFUNDED, REFUNDED -> { done++; doneTotal = doneTotal.add(r.grandTotal()); }
                case ON_CREDIT -> { credit++; creditTotal = creditTotal.add(r.grandTotal()); }
                case CANCELLED -> cancelled++;
                case DRAFT, HELD -> open++;
            }
        }
        return new Totals(done, doneTotal, credit, creditTotal, cancelled, open);
    }

    private Map<UUID, String> terminalCodes(UUID branchId) {
        Map<UUID, String> codes = new HashMap<>();
        terminals.findByHotelBranch(branchId).forEach(t -> codes.put(t.id(), t.code()));
        return codes;
    }
}

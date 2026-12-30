package rw.afriteck.pms.web.pos;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.pos.dtos.*;
import rw.afriteck.pms.pos.enums.ESaleStatus;
import rw.afriteck.pms.pos.security.PosPermissions;
import rw.afriteck.pms.pos.service.POSRegisterSessionService;
import rw.afriteck.pms.pos.service.POSSaleService;
import rw.afriteck.pms.pos.service.POSTerminalService;
import rw.afriteck.pms.web.support.Flash;
import rw.afriteck.pms.web.support.UiUser;

import java.util.*;

/**
 * The cashier's starting point: the terminals of the account's branch, each with its open shift (if any), the sales
 * still in progress on it, and the buttons to open or close the shift and to start a sale.
 * Selling is tied to a branch, so a hotel-wide account (no branch in its token) only gets an explanation here and
 * uses the Sales and Shifts lists, which have a branch picker.
 */
@Controller
@RequiredArgsConstructor
class RegisterController {

    private final POSTerminalService terminals;
    private final POSRegisterSessionService sessions;
    private final POSSaleService sales;
    private final StaffNames staffNames;
    private final UiUser uiUser;

    record TerminalCard(POSTerminalResponse terminal, POSRegisterSessionResponse session, String cashierName,
                        List<POSSaleSummaryResponse> openSales) {
        public boolean open() { return session != null; }
    }

    @GetMapping("/pos/register")
    @PreAuthorize(PosAccess.REGISTER)
    String view(@AuthenticationPrincipal StaffPrincipal me, Model model) {
        UUID branchId = me.hotelBranchId();
        model.addAttribute("needsBranch", branchId == null);
        model.addAttribute("canOpen", uiUser.has(PosPermissions.Code.SESSION_MANAGE));
        model.addAttribute("canSell", uiUser.has(PosPermissions.Code.SALE_CREATE));
        model.addAttribute("canCancel", uiUser.has(PosPermissions.Code.SALE_CANCEL));

        List<TerminalCard> cards = List.of();
        Map<UUID, String> names = Map.of();
        if (branchId != null) {
            names = staffNames.forBranch(branchId);
            boolean seeSales = uiUser.hasAny(PosPermissions.Code.SALE_CREATE, PosPermissions.Code.SALE_VIEW);
            Map<UUID, String> finalNames = names;
            cards = terminals.findByHotelBranch(branchId).stream()
                    .filter(t -> t.status() == ERecordStatus.ACTIVE)
                    .sorted(Comparator.comparing(POSTerminalResponse::code, String.CASE_INSENSITIVE_ORDER))
                    .map(t -> {
                        POSRegisterSessionResponse s = sessions.findActiveSession(t.id()).orElse(null);
                        List<POSSaleSummaryResponse> open = s == null || !seeSales ? List.of() : sales.findOpenBySession(s.id());
                        return new TerminalCard(t, s, s == null ? null : finalNames.getOrDefault(s.cashierId(), "-"), open);
                    })
                    .toList();
        }
        model.addAttribute("cards", cards);
        model.addAttribute("names", names);
        model.addAttribute("myStaffId", me.staffId());
        return "pos/register";
    }

    // ------------------------------------------------------------------ shift

    @PostMapping("/pos/terminals/{terminalId}/open")
    @PreAuthorize(PosPermissions.Has.SESSION_MANAGE)
    String open(@PathVariable UUID terminalId, @Valid @ModelAttribute CashForm form, BindingResult result,
                RedirectAttributes ra) {
        if (result.hasErrors()) {
            return flash(ra, Flash.error("pos.cash.invalid"), "/pos/register");
        }
        try {
            sessions.open(new OpenRegisterSessionRequest(terminalId, form.getAmount()));
            return flash(ra, Flash.success("pos.session.openedOk"), "/pos/register");
        } catch (BusinessException e) {
            return flash(ra, Flash.of(e), "/pos/register");
        }
    }

    @PostMapping("/pos/sessions/{sessionId}/close")
    @PreAuthorize(PosPermissions.Has.SESSION_MANAGE)
    String close(@PathVariable UUID sessionId, @Valid @ModelAttribute CloseForm form, BindingResult result,
                 RedirectAttributes ra) {
        if (result.hasErrors()) {
            return flash(ra, Flash.error("pos.cash.invalid"), "/pos/register");
        }
        try {
            POSRegisterSessionResponse closed = sessions.close(sessionId,
                    new CloseRegisterSessionRequest(form.getAmount(), form.getCard(), form.getMobileMoney()));
            return flash(ra, closed.hasDifference() ? Flash.error("pos.session.closedDiff") : Flash.success("pos.session.closedOk"),
                    "/pos/sessions/" + sessionId);
        } catch (BusinessException e) {
            return flash(ra, Flash.of(e), "/pos/register");
        }
    }

    // ------------------------------------------------------------------ start a sale

    /** Reuses the cashier's own empty draft instead of piling up blank sales. */
    @PostMapping("/pos/terminals/{terminalId}/sales")
    @PreAuthorize(PosPermissions.Has.SALE_CREATE)
    String startSale(@PathVariable UUID terminalId, @AuthenticationPrincipal StaffPrincipal me, RedirectAttributes ra) {
        try {
            POSRegisterSessionResponse session = sessions.findActiveSession(terminalId).orElse(null);
            if (session == null) {
                return flash(ra, Flash.error("pos.session.none"), "/pos/register");
            }
            Optional<POSSaleSummaryResponse> mine = sales.findOpenBySession(session.id()).stream()
                    .filter(s -> s.status() == ESaleStatus.DRAFT && me.staffId().equals(s.cashierId())
                            && s.grandTotal().signum() == 0)
                    .findFirst();
            UUID saleId = mine.map(POSSaleSummaryResponse::id)
                    .orElseGet(() -> sales.create(new CreateSaleRequest(terminalId, null)).id());
            return "redirect:/pos/sales/" + saleId;
        } catch (BusinessException e) {
            return flash(ra, Flash.of(e), "/pos/register");
        }
    }

    private static String flash(RedirectAttributes ra, Flash flash, String to) {
        ra.addFlashAttribute("flash", flash);
        return "redirect:" + to;
    }
}

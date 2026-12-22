package rw.afriteck.pms.web.pos;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.pos.dtos.POSSaleSummaryResponse;
import rw.afriteck.pms.pos.enums.ESaleStatus;
import rw.afriteck.pms.pos.security.PosPermissions;
import rw.afriteck.pms.pos.service.POSSaleService;
import rw.afriteck.pms.web.support.PageView;
import rw.afriteck.pms.web.support.UiUser;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The sales list of a branch: find a sale, open its receipt, continue or cancel one that is still in progress. */
@Controller
@RequiredArgsConstructor
class SalesController {

    private static final int PAGE_SIZE = 20;

    private final PosScope scope;
    private final POSSaleService sales;
    private final StaffNames staffNames;
    private final UiUser uiUser;

    @GetMapping("/pos/sales")
    @PreAuthorize(PosPermissions.Has.SALE_VIEW)
    String list(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                @RequestParam(required = false) ESaleStatus status, @RequestParam(required = false) UUID sessionId,
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                @RequestParam(defaultValue = "0") int page, Model model) {
        PosScope.Scope s = scope.resolve(me, branchId);
        model.addAttribute("scope", s);
        model.addAttribute("statuses", ESaleStatus.values());
        model.addAttribute("status", status);
        model.addAttribute("sessionId", sessionId);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        model.addAttribute("canCancel", uiUser.has(PosPermissions.Code.SALE_CANCEL));
        model.addAttribute("canSell", uiUser.has(PosPermissions.Code.SALE_CREATE));

        Page<POSSaleSummaryResponse> result = s.branch() == null ? Page.empty()
                : sales.search(s.branchId(), status, sessionId, from, to,
                PageRequest.of(Math.max(0, page), PAGE_SIZE, Sort.by(Sort.Direction.DESC, "createdAt")));
        model.addAttribute("page", PageView.of(result, r -> r));
        Map<UUID, String> names = s.branch() == null ? Map.of() : staffNames.forBranch(s.branchId());
        model.addAttribute("names", names);
        model.addAttribute("payments", result.isEmpty() ? Map.of()
                : sales.paymentsOf(result.getContent().stream().map(POSSaleSummaryResponse::id).toList()));
        return "pos/sales";
    }
}

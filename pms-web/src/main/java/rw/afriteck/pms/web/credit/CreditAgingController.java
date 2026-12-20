package rw.afriteck.pms.web.credit;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.credit.security.CreditPermissions;
import rw.afriteck.pms.credit.service.CreditReportService;
import rw.afriteck.pms.property.dtos.HotelBranchResponse;
import rw.afriteck.pms.property.service.HotelBranchService;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Who owes what, by how long overdue. A branch-bound account sees the debts that arose in its own branch; a
 * hotel-wide account sees the whole hotel or filters by branch.
 */
@Controller
@RequestMapping("/credit/aging")
@RequiredArgsConstructor
class CreditAgingController {

    private final CreditReportService reports;
    private final HotelBranchService branches;

    @GetMapping
    @PreAuthorize(CreditPermissions.Has.REPORT_VIEW)
    String aging(@AuthenticationPrincipal StaffPrincipal me, @RequestParam(required = false) UUID branchId,
                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf, Model model) {
        boolean locked = me.hotelBranchId() != null;
        List<HotelBranchResponse> all = branches.findByHotelAndActive(me.hotelId(), PageRequest.of(0, 100)).getContent().stream()
                .sorted(Comparator.comparing(HotelBranchResponse::name, String.CASE_INSENSITIVE_ORDER)).toList();
        UUID chosen = locked ? me.hotelBranchId()
                : all.stream().anyMatch(b -> b.id().equals(branchId)) ? branchId : null;      // ignore a foreign id
        LocalDate date = asOf == null ? LocalDate.now() : asOf;

        model.addAttribute("report", reports.agingReport(chosen, date));
        model.addAttribute("branches", all);
        model.addAttribute("branchId", chosen);
        model.addAttribute("branchLocked", locked);
        model.addAttribute("asOf", date);
        return "credit/aging";
    }
}

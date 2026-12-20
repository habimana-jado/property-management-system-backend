package rw.afriteck.pms.web.expense;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.expense.dtos.ExpenseSummaryResponse;
import rw.afriteck.pms.expense.security.ExpensePermissions;
import rw.afriteck.pms.expense.service.ExpenseReportService;

import java.time.LocalDate;

/** What the hotel owes its vendors (aging) and what it spent in a period (by category). */
@Controller

class ReportWebController {

    private final ExpenseReportService reports;

    ReportWebController(ExpenseReportService reports) {
        this.reports = reports;
    }

    @GetMapping("/expense/payables")
    @PreAuthorize(ExpensePermissions.Has.REPORT_VIEW)
    String payables(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf, Model model) {
        LocalDate date = asOf == null ? LocalDate.now() : asOf;
        model.addAttribute("report", reports.payablesAging(date));
        model.addAttribute("asOf", date);
        return "expense/payables";
    }

    @GetMapping("/expense/summary")
    @PreAuthorize(ExpensePermissions.Has.REPORT_VIEW)
    String summary(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to, Model model) {
        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.withDayOfMonth(1) : from;
        model.addAttribute("from", start);
        model.addAttribute("to", end);
        try {
            ExpenseSummaryResponse report = reports.summary(start, end);
            model.addAttribute("report", report);
            java.math.BigDecimal max = report.byCategory().stream().map(c -> c.total())
                    .max(java.util.Comparator.naturalOrder()).orElse(java.math.BigDecimal.ONE);
            java.util.Map<java.util.UUID, Integer> percents = new java.util.HashMap<>();
            report.byCategory().forEach(c -> percents.put(c.categoryId(), max.signum() <= 0 ? 0
                    : c.total().multiply(java.math.BigDecimal.valueOf(100)).divide(max, 0, java.math.RoundingMode.HALF_UP).intValue()));
            model.addAttribute("percents", percents);
        } catch (BusinessException e) {
            model.addAttribute("error", e.getMessage());
        }
        return "expense/summary";
    }
}

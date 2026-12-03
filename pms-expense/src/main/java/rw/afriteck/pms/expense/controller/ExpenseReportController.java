package rw.afriteck.pms.expense.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import rw.afriteck.pms.expense.dtos.ExpenseSummaryResponse;
import rw.afriteck.pms.expense.dtos.PayablesAgingResponse;
import rw.afriteck.pms.expense.security.ExpensePermissions;
import rw.afriteck.pms.expense.service.ExpenseReportService;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/pms/expense/reports")
@RequiredArgsConstructor
public class ExpenseReportController {

    private final ExpenseReportService reportService;

    @GetMapping("/payables-aging")
    @PreAuthorize(ExpensePermissions.Has.REPORT_VIEW)
    public PayablesAgingResponse payablesAging(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        return reportService.payablesAging(asOf != null ? asOf : LocalDate.now());
    }

    @GetMapping("/summary")
    @PreAuthorize(ExpensePermissions.Has.REPORT_VIEW)
    public ExpenseSummaryResponse summary(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reportService.summary(from, to);
    }
}

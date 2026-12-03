package rw.afriteck.pms.expense.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import rw.afriteck.pms.expense.dtos.BillFilter;
import rw.afriteck.pms.expense.dtos.CreateVendorBillRequest;
import rw.afriteck.pms.expense.dtos.ReasonRequest;
import rw.afriteck.pms.expense.dtos.RecordVendorPaymentRequest;
import rw.afriteck.pms.expense.dtos.VendorBillResponse;
import rw.afriteck.pms.expense.dtos.VendorBillSummaryResponse;
import rw.afriteck.pms.expense.enums.EVendorBillStatus;
import rw.afriteck.pms.expense.security.ExpensePermissions;
import rw.afriteck.pms.expense.service.VendorBillService;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/pms/expense/vendor-bills")
@RequiredArgsConstructor
public class VendorBillController {

    private final VendorBillService billService;

    @PostMapping
    @PreAuthorize(ExpensePermissions.Has.BILL_RECORD)
    public ResponseEntity<VendorBillResponse> create(@Valid @RequestBody CreateVendorBillRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(billService.create(request));
    }

    @GetMapping
    @PreAuthorize(ExpensePermissions.Has.BILL_VIEW)
    public Page<VendorBillSummaryResponse> list(
            @RequestParam(required = false) EVendorBillStatus status,
            @RequestParam(required = false) UUID vendorId,
            @RequestParam(required = false) UUID branchId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "false") boolean overdueOnly,
            @PageableDefault(size = 20, sort = "billDate", direction = Sort.Direction.DESC) Pageable pageable) {
        return billService.list(new BillFilter(status, vendorId, branchId, from, to, overdueOnly), pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize(ExpensePermissions.Has.BILL_VIEW)
    public VendorBillResponse get(@PathVariable UUID id) {
        return billService.get(id);
    }

    @PostMapping("/{id}/payments")
    @PreAuthorize(ExpensePermissions.Has.PAYMENT_RECORD)
    public VendorBillResponse recordPayment(@PathVariable UUID id,
                                            @Valid @RequestBody RecordVendorPaymentRequest request) {
        return billService.recordPayment(id, request);
    }

    @PostMapping("/{id}/payments/{paymentId}/void")
    @PreAuthorize(ExpensePermissions.Has.PAYMENT_VOID)
    public VendorBillResponse voidPayment(@PathVariable UUID id, @PathVariable UUID paymentId,
                                          @Valid @RequestBody ReasonRequest request) {
        return billService.voidPayment(id, paymentId, request.reason());
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize(ExpensePermissions.Has.BILL_CANCEL)
    public VendorBillResponse cancel(@PathVariable UUID id, @Valid @RequestBody ReasonRequest request) {
        return billService.cancel(id, request.reason());
    }
}

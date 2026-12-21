package rw.afriteck.pms.restaurant.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import rw.afriteck.pms.restaurant.enums.EBillStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import rw.afriteck.pms.restaurant.dtos.BillDetailResponse;
import rw.afriteck.pms.restaurant.dtos.BillSearchCriteria;
import rw.afriteck.pms.restaurant.dtos.BillSummaryResponse;
import rw.afriteck.pms.restaurant.dtos.RecordPaymentRequest;
import rw.afriteck.pms.restaurant.dtos.CompBillRequest;
import rw.afriteck.pms.restaurant.dtos.TableBillResponse;
import rw.afriteck.pms.restaurant.dtos.VoidItemRequest;
import rw.afriteck.pms.restaurant.security.RestaurantPermissions;
import rw.afriteck.pms.restaurant.service.OrderService;
import rw.afriteck.pms.restaurant.service.TableBillService;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/pms/restaurant/table-bills")
@RequiredArgsConstructor
public class TableBillController {

    private final OrderService orderService;
    private final TableBillService tableBillService;

    @GetMapping
    @PreAuthorize(RestaurantPermissions.Has.BILL_VIEW)
    public ResponseEntity<Page<BillSummaryResponse>> searchBills(
            @RequestParam(required = false) UUID branchId, @RequestParam(required = false) UUID restaurantId,
            @RequestParam(required = false) EBillStatus status, @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to, @RequestParam(required = false) String billNo,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(tableBillService.searchBills(new BillSearchCriteria(branchId, restaurantId, status, from, to, billNo),
                PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100))));
    }

    @GetMapping("/{tableBillId}")
    @PreAuthorize(RestaurantPermissions.Has.BILL_VIEW)
    public ResponseEntity<BillDetailResponse> getBill(@PathVariable UUID tableBillId) {
        return ResponseEntity.ok(tableBillService.getBillDetail(tableBillId));
    }

    @PostMapping("/{itemId}/void")
    @PreAuthorize(RestaurantPermissions.Has.BILL_VOID_ITEM)
    public ResponseEntity<TableBillResponse> voidItemOrder(
            @PathVariable UUID itemId,
            @Valid @RequestBody VoidItemRequest request) {
        TableBillResponse response = orderService.voidItem(itemId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{tableBillId}/payments")
    @PreAuthorize(RestaurantPermissions.Has.BILL_PAY)
    public ResponseEntity<TableBillResponse> recordPayment(
            @PathVariable UUID tableBillId,
            @Valid @RequestBody RecordPaymentRequest request) {
        TableBillResponse response = tableBillService.recordPayment(tableBillId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{tableBillId}/comp")
    @PreAuthorize(RestaurantPermissions.Has.BILL_COMP)
    public ResponseEntity<TableBillResponse> compBill(
            @PathVariable UUID tableBillId,
            @Valid @RequestBody CompBillRequest request) {
        TableBillResponse response = tableBillService.compBill(tableBillId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

}

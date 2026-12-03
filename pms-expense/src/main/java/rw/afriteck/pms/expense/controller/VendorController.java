package rw.afriteck.pms.expense.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import rw.afriteck.pms.expense.dtos.CreateVendorRequest;
import rw.afriteck.pms.expense.dtos.VendorResponse;
import rw.afriteck.pms.expense.security.ExpensePermissions;
import rw.afriteck.pms.expense.service.VendorService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/pms/expense/vendors")
@RequiredArgsConstructor
public class VendorController {

    private final VendorService vendorService;

    @PostMapping
    @PreAuthorize(ExpensePermissions.Has.VENDOR_MANAGE)
    public ResponseEntity<VendorResponse> create(@Valid @RequestBody CreateVendorRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vendorService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize(ExpensePermissions.Has.VENDOR_MANAGE)
    public VendorResponse update(@PathVariable UUID id, @Valid @RequestBody CreateVendorRequest request) {
        return vendorService.update(id, request);
    }

    @GetMapping
    @PreAuthorize(ExpensePermissions.Has.VENDOR_VIEW)
    public Page<VendorResponse> list(@PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return vendorService.list(pageable);
    }

    @GetMapping("/search")
    @PreAuthorize(ExpensePermissions.Has.VENDOR_VIEW)
    public List<VendorResponse> search(@RequestParam(required = false) String q) {
        return vendorService.search(q);
    }

    @GetMapping("/{id}")
    @PreAuthorize(ExpensePermissions.Has.VENDOR_VIEW)
    public VendorResponse get(@PathVariable UUID id) {
        return vendorService.get(id);
    }

    @PatchMapping("/{id}/activate")
    @PreAuthorize(ExpensePermissions.Has.VENDOR_MANAGE)
    public VendorResponse activate(@PathVariable UUID id) {
        return vendorService.activate(id);
    }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize(ExpensePermissions.Has.VENDOR_MANAGE)
    public VendorResponse deactivate(@PathVariable UUID id) {
        return vendorService.deactivate(id);
    }
}

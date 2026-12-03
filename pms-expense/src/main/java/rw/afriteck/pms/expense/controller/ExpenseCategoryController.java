package rw.afriteck.pms.expense.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import rw.afriteck.pms.expense.dtos.ExpenseCategoryRequest;
import rw.afriteck.pms.expense.dtos.ExpenseCategoryResponse;
import rw.afriteck.pms.expense.security.ExpensePermissions;
import rw.afriteck.pms.expense.service.ExpenseCategoryService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/pms/expense/categories")
@RequiredArgsConstructor
public class ExpenseCategoryController {

    private final ExpenseCategoryService categoryService;

    /** Whoever enters bills needs to see the categories, so listing needs only the bill-view permission. */
    @GetMapping
    @PreAuthorize(ExpensePermissions.Has.BILL_VIEW)
    public List<ExpenseCategoryResponse> list(@RequestParam(defaultValue = "true") boolean activeOnly) {
        return categoryService.list(activeOnly);
    }

    @PostMapping
    @PreAuthorize(ExpensePermissions.Has.CATEGORY_MANAGE)
    public ResponseEntity<ExpenseCategoryResponse> create(@Valid @RequestBody ExpenseCategoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize(ExpensePermissions.Has.CATEGORY_MANAGE)
    public ExpenseCategoryResponse update(@PathVariable UUID id, @Valid @RequestBody ExpenseCategoryRequest request) {
        return categoryService.update(id, request);
    }

    @PatchMapping("/{id}/activate")
    @PreAuthorize(ExpensePermissions.Has.CATEGORY_MANAGE)
    public ExpenseCategoryResponse activate(@PathVariable UUID id) {
        return categoryService.activate(id);
    }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize(ExpensePermissions.Has.CATEGORY_MANAGE)
    public ExpenseCategoryResponse deactivate(@PathVariable UUID id) {
        return categoryService.deactivate(id);
    }
}

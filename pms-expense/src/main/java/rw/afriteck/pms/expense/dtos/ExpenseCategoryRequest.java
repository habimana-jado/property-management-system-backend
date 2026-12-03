package rw.afriteck.pms.expense.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import rw.afriteck.pms.expense.enums.EExpenseKind;

public record ExpenseCategoryRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull EExpenseKind kind) {}

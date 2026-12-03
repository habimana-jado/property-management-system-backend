package rw.afriteck.pms.expense.dtos;

import rw.afriteck.pms.common.enums.ERecordStatus;
import rw.afriteck.pms.expense.enums.EExpenseKind;

import java.util.UUID;

public record ExpenseCategoryResponse(UUID id, String name, EExpenseKind kind, ERecordStatus status) {}

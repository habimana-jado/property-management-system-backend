package rw.afriteck.pms.expense.dtos;

import rw.afriteck.pms.expense.enums.EExpenseKind;

import java.math.BigDecimal;
import java.util.UUID;

public record CategoryTotal(UUID categoryId, String categoryName, EExpenseKind kind, BigDecimal total) {}

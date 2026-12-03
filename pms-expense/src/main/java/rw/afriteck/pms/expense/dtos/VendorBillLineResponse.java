package rw.afriteck.pms.expense.dtos;

import rw.afriteck.pms.expense.enums.EExpenseKind;

import java.math.BigDecimal;
import java.util.UUID;

public record VendorBillLineResponse(UUID id, int lineNo, String description, UUID categoryId, String categoryName,
                                     EExpenseKind categoryKind, BigDecimal quantity, BigDecimal unitPrice,
                                     BigDecimal lineTotal) {}

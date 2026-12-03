package rw.afriteck.pms.expense.dtos;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Costs incurred between two dates (by bill date), whether or not they are paid yet. Cancelled bills are left out. */
public record ExpenseSummaryResponse(LocalDate from, LocalDate to, List<CategoryTotal> byCategory,
                                     BigDecimal costOfGoods, BigDecimal operating, BigDecimal tax,
                                     BigDecimal grandTotal) {}

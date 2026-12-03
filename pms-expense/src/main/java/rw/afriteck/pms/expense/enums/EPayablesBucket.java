package rw.afriteck.pms.expense.enums;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** How far past its due date an unpaid bill is. A bill with no due date is treated as not yet due. */
public enum EPayablesBucket {
    CURRENT, DAYS_1_30, DAYS_31_60, DAYS_61_90, OVER_90;

    public static EPayablesBucket of(LocalDate dueDate, LocalDate asOf) {
        if (dueDate == null) {
            return CURRENT;
        }
        long daysOverdue = ChronoUnit.DAYS.between(dueDate, asOf);
        if (daysOverdue <= 0)  return CURRENT;
        if (daysOverdue <= 30) return DAYS_1_30;
        if (daysOverdue <= 60) return DAYS_31_60;
        if (daysOverdue <= 90) return DAYS_61_90;
        return OVER_90;
    }
}

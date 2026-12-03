package rw.afriteck.pms.expense.dtos;

import java.time.LocalDate;
import java.util.List;

/** What the hotel owes its vendors, grouped by how overdue it is. Largest debt first. */
public record PayablesAgingResponse(LocalDate asOf, List<VendorPayablesRow> vendors, PayablesBuckets grandTotals) {}

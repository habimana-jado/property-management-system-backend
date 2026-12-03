package rw.afriteck.pms.expense.dtos;

import java.util.UUID;

public record VendorPayablesRow(UUID vendorId, String vendorName, PayablesBuckets totals) {}

package rw.afriteck.pms.web.expense;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;
import rw.afriteck.pms.common.enums.EPaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One vendor invoice: header, lines and, optionally, the payment made on delivery.
 * Rows of the lines table that the user left empty or removed are ignored; a row that is started must be complete.
 */
@Getter
@Setter
public class BillForm {

    public static final int INITIAL_LINES = 3;

    @NotNull
    private UUID vendorId;

    private UUID branchId;                      // empty = the whole hotel (hotel-wide accounts only)

    @Size(max = 60)
    private String vendorInvoiceNo;

    @NotNull
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate billDate = LocalDate.now();

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dueDate;

    @DecimalMin("0.00")
    @Digits(integer = 10, fraction = 2)
    private BigDecimal taxAmount;

    @Size(max = 500)
    private String notes;

    private List<Line> lines = new ArrayList<>();

    // ---- paid on delivery
    private boolean payNow;

    @DecimalMin("0.01")
    @Digits(integer = 10, fraction = 2)
    private BigDecimal payAmount;

    private EPaymentMethod payMethod = EPaymentMethod.CASH;

    @Size(max = 100)
    private String payReference;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate paidOn;

    public BillForm() {
        for (int i = 0; i < INITIAL_LINES; i++) lines.add(new Line());
    }

    @Getter
    @Setter
    public static class Line {
        @Size(max = 255)
        private String description;

        private UUID categoryId;

        private BigDecimal quantity = BigDecimal.ONE;

        private BigDecimal unitPrice;

        /** A row counts as started when the user typed a description or a price. */
        public boolean started() {
            return (description != null && !description.isBlank()) || unitPrice != null;
        }

        public boolean complete() {
            return description != null && !description.isBlank() && categoryId != null
                    && quantity != null && quantity.compareTo(new BigDecimal("0.001")) >= 0
                    && unitPrice != null && unitPrice.signum() >= 0;
        }
    }

    public List<Line> startedLines() {
        return lines.stream().filter(l -> l != null && l.started()).toList();
    }
}

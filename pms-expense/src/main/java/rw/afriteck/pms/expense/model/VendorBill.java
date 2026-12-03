package rw.afriteck.pms.expense.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rw.afriteck.pms.common.tenant.AuditableTenantOwned;
import rw.afriteck.pms.expense.enums.EVendorBillStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * What the hotel owes a vendor for one invoice. The bill's lines say what it was for (goods, transport, ...),
 * the payments say how much has been paid. amountPaid is kept in step with the payments by VendorBillService,
 * always while holding the row lock.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "expense_vendor_bill",
        indexes = {
                @Index(name = "idx_vendor_bill_vendor", columnList = "vendor_id"),
                @Index(name = "idx_vendor_bill_status_due", columnList = "status, due_date")
        })
public class VendorBill extends AuditableTenantOwned {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vendor_id", nullable = false)
    private Vendor vendor;

    /** The branch the cost belongs to. Null means a hotel-wide cost (e.g. the electricity bill of the whole building). */
    @Column(name = "branch_id")
    private UUID branchId;

    @Column(name = "vendor_invoice_no", length = 60)
    private String vendorInvoiceNo;

    @Column(name = "bill_date", nullable = false)
    private LocalDate billDate;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EVendorBillStatus status = EVendorBillStatus.UNPAID;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(name = "tax_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal taxAmount = BigDecimal.ZERO;

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(name = "amount_paid", nullable = false, precision = 19, scale = 2)
    private BigDecimal amountPaid = BigDecimal.ZERO;

    @Column(length = 500)
    private String notes;

    /** The stock receipt this invoice covers, when there is one. A plain reference: the expense module never reads stock data. */
    @Column(name = "stock_document_id")
    private UUID stockDocumentId;

    @Column(name = "cancel_reason", length = 255)
    private String cancelReason;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @OneToMany(mappedBy = "bill", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lineNo")
    private List<VendorBillLine> lines = new ArrayList<>();

    public void addLine(VendorBillLine line) {
        line.setBill(this);
        lines.add(line);
    }

    public BigDecimal balance() {
        return totalAmount.subtract(amountPaid);
    }

    public boolean isOpen() {
        return status == EVendorBillStatus.UNPAID || status == EVendorBillStatus.PARTIALLY_PAID;
    }

    public boolean isOverdue(LocalDate today) {
        return isOpen() && dueDate != null && dueDate.isBefore(today);
    }
}

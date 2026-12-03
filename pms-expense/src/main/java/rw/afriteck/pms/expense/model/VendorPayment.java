package rw.afriteck.pms.expense.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rw.afriteck.pms.common.enums.EPaymentMethod;
import rw.afriteck.pms.common.tenant.AuditableTenantOwned;
import rw.afriteck.pms.expense.enums.EVendorPaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Money paid OUT to a vendor. Kept apart from pms-payment, which records money received from customers. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "expense_vendor_payment",
        indexes = @Index(name = "idx_vendor_payment_bill", columnList = "bill_id"))
public class VendorPayment extends AuditableTenantOwned {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bill_id", nullable = false)
    private VendorBill bill;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EPaymentMethod method;

    @Column(name = "paid_on", nullable = false)
    private LocalDate paidOn;

    /** A cheque number, a mobile-money transaction id, a receipt number. */
    @Column(length = 100)
    private String reference;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EVendorPaymentStatus status = EVendorPaymentStatus.COMPLETED;

    @Column(name = "void_reason", length = 255)
    private String voidReason;

    @Column(name = "voided_at")
    private Instant voidedAt;
}

package rw.afriteck.pms.pos.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rw.afriteck.pms.common.audit.Auditable;
import rw.afriteck.pms.common.tenant.AuditableTenantOwned;
import rw.afriteck.pms.common.discount.EDiscountType;
import rw.afriteck.pms.pos.enums.ESaleStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "pos_sale",
        uniqueConstraints = @UniqueConstraint(columnNames = {"hotel_branch_id", "sale_number"}))
@Getter @Setter @NoArgsConstructor
public class POSSale extends AuditableTenantOwned {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "sale_number", nullable = false, length = 30)
    private String saleNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ESaleStatus status = ESaleStatus.DRAFT;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(name = "discount_total", nullable = false, precision = 10, scale = 2)
    private BigDecimal discountTotal = BigDecimal.ZERO;

    /** The discount rule ({@code discountTotal} is its money value, recomputed whenever the cart changes). */
    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type", length = 20)
    private EDiscountType discountType;

    @Column(name = "discount_value", precision = 10, scale = 2)
    private BigDecimal discountValue;

    @Column(name = "discount_reason")
    private String discountReason;

    @Column(name = "discounted_by_user_id")
    private UUID discountedByUserId;

    @Column(name = "discounted_at")
    private Instant discountedAt;

    @Column(name = "tax_total", nullable = false, precision = 10, scale = 2)
    private BigDecimal taxTotal = BigDecimal.ZERO;

    @Column(name = "grand_total", nullable = false, precision = 10, scale = 2)
    private BigDecimal grandTotal = BigDecimal.ZERO;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "customer_id")
    private UUID customerId; // nullable — walk-in default

    @Column(name = "cashier_id", nullable = false)
    private UUID cashierId;

    @Column(name = "hotel_branch_id", nullable = false)
    private UUID hotelBranchId;

    @ManyToOne
    @JoinColumn(name = "register_session_id", nullable = false)
    private POSRegisterSession registerSession;



}

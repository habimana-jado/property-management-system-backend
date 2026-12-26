package rw.afriteck.pms.restaurant.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rw.afriteck.pms.common.audit.Auditable;
import rw.afriteck.pms.common.tenant.AuditableTenantOwned;
import rw.afriteck.pms.common.discount.EDiscountType;
import rw.afriteck.pms.restaurant.enums.EBillStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "table_bills")
public class TableBill extends AuditableTenantOwned {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(nullable = false)
    private String billNo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EBillStatus billStatus;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal subtotal;
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal taxAmount;
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal discountAmount;
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount;

    /** The discount rule (the money value is {@code discountAmount}, recomputed whenever the items change). */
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

    @Column(name = "merged_into_bill_id")
    private UUID mergedIntoBillId;
    @Column(name = "split_from_bill_id")
    private UUID splitFromBillId;

    @Column(name = "comp_reason")
    private String compReason;

    @Column(name = "comp_authorized_by")
    private String compAuthorizedBy;

    @Column(name = "comped_at")
    private Instant compedAt;

    @ManyToOne
    @JoinColumn(name = "table_master_id")
    private TableMaster tableMaster;
}

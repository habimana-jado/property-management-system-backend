package rw.afriteck.pms.pos.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rw.afriteck.pms.common.audit.Auditable;
import rw.afriteck.pms.common.tenant.AuditableTenantOwned;
import rw.afriteck.pms.pos.enums.ERegisterSessionStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "pos_register_session")
@Getter
@Setter
@NoArgsConstructor
public class POSRegisterSession extends AuditableTenantOwned {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "opening_cash", nullable = false, precision = 10, scale = 2)
    private BigDecimal openingCash;

    @Column(name = "expected_closing_cash", precision = 10, scale = 2)
    private BigDecimal expectedClosingCash; // computed at close time: opening + cash sales - cash refunds

    @Column(name = "actual_closing_cash", precision = 10, scale = 2)
    private BigDecimal actualClosingCash; // counted by cashier at close

    @Column(precision = 10, scale = 2)
    private BigDecimal variance; // actual - expected, flagged if non-zero

    // ---- reconciliation of the non-cash methods, filled at close (null on shifts closed before this existed)
    @Column(name = "expected_card", precision = 10, scale = 2)
    private BigDecimal expectedCard;            // card payments recorded on this shift's sales

    @Column(name = "declared_card", precision = 10, scale = 2)
    private BigDecimal declaredCard;            // total the cashier read off the card terminal

    @Column(name = "card_variance", precision = 10, scale = 2)
    private BigDecimal cardVariance;            // declared - expected

    @Column(name = "expected_mobile_money", precision = 10, scale = 2)
    private BigDecimal expectedMobileMoney;

    @Column(name = "declared_mobile_money", precision = 10, scale = 2)
    private BigDecimal declaredMobileMoney;

    @Column(name = "mobile_money_variance", precision = 10, scale = 2)
    private BigDecimal mobileMoneyVariance;

    @Column(name = "credit_sales_total", precision = 10, scale = 2)
    private BigDecimal creditSalesTotal;        // sold on credit and not paid up front: customer debt, not money

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ERegisterSessionStatus status = ERegisterSessionStatus.OPEN;

    @Column(name = "opened_at", nullable = false, updatable = false)
    private LocalDateTime openedAt = LocalDateTime.now();

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "hotel_branch_id", nullable = false)
    private UUID hotelBranchId;

    @Column(name = "cashier_id", nullable = false)
    private UUID cashierId; // FK to Staff (pms-auth)

    @ManyToOne
    @JoinColumn(name = "terminal_id", nullable = false)
    private POSTerminal terminal;


}

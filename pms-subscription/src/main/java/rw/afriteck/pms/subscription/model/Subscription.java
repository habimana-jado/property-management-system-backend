package rw.afriteck.pms.subscription.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * One per hotel. Platform data: it carries an explicit hotel id (not the tenant filter) because operators, who work
 * outside any hotel, read it too; hotel-side code always uses the signed-in hotel, never an id from a request.
 * The stored status is refreshed daily; what people may do is always computed from the dates (see SubscriptionRules).
 */
@Entity
@Table(name = "subscription")
@Getter
@Setter
public class Subscription {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "hotel_id", nullable = false, updatable = false, unique = true)
    private UUID hotelId;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "plan_id", nullable = false)
    private Plan plan;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SubscriptionStatus status = SubscriptionStatus.TRIAL;

    /** Free of charge by decision of the platform: never restricted, never reminded. */
    @Column(nullable = false)
    private boolean complimentary;

    /** True once a payment was confirmed: the running period is paid, not a trial. */
    @Column(name = "ever_paid", nullable = false)
    private boolean everPaid;

    /** Last day of the running trial or paid period. */
    @Column(name = "period_end", nullable = false)
    private LocalDate periodEnd;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}

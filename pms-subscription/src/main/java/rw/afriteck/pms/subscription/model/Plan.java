package rw.afriteck.pms.subscription.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

/** What a hotel can subscribe to. One monthly price (the one-time setup is part of it, D53); managed by operators. */
@Entity
@Table(name = "subscription_plan")
@Getter
@Setter
public class Plan {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 30)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "monthly_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal monthlyPrice = BigDecimal.ZERO;

    @Column(nullable = false, length = 3)
    private String currency = "RWF";

    @Column(name = "trial_days", nullable = false)
    private int trialDays = 14;

    @Column(nullable = false)
    private boolean active = true;
}

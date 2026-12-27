package rw.afriteck.pms.subscription.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** What a platform operator did to a hotel, and why. Never edited or deleted. */
@Entity
@Table(name = "operator_audit")
@Getter
@Setter
public class OperatorAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "operator_name", nullable = false, length = 100)
    private String operatorName;

    @Column(nullable = false, length = 60)
    private String action;

    @Column(name = "hotel_id")
    private UUID hotelId;

    @Column(length = 500)
    private String detail;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}

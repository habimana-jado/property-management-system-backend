package rw.afriteck.pms.notification.outbox;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A message to send. Platform-level data (sign-up emails exist before any hotel does), so it carries an optional
 * hotel id instead of the tenant filter. The parameters are removed once the message has been sent.
 */
@Entity
@Table(name = "notification_outbox")
@Getter
@Setter
public class OutboxMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "hotel_id")
    private UUID hotelId;

    @Column(nullable = false, length = 20)
    private String channel = "EMAIL";

    @Column(nullable = false)
    private String recipient;

    @Column(name = "template_code", nullable = false, length = 60)
    private String templateCode;

    @Column(nullable = false, length = 10)
    private String locale;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OutboxStatus status = OutboxStatus.PENDING;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "notification_outbox_param", joinColumns = @JoinColumn(name = "outbox_id"))
    @MapKeyColumn(name = "param_name", length = 60)
    @Column(name = "param_value", nullable = false, columnDefinition = "text")
    private Map<String, String> params = new HashMap<>();
}

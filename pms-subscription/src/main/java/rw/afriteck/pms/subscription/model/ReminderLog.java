package rw.afriteck.pms.subscription.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/** Remembers which reminder was sent for which period, so a rerun of the daily job never emails twice. */
@Entity
@Table(name = "subscription_reminder", uniqueConstraints =
        @UniqueConstraint(name = "uk_subscription_reminder", columnNames = {"subscription_id", "reminder_key"}))
@Getter
@Setter
public class ReminderLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "subscription_id", nullable = false)
    private UUID subscriptionId;

    @Column(name = "reminder_key", nullable = false, length = 60)
    private String reminderKey;

    @Column(name = "sent_at", nullable = false)
    private Instant sentAt;
}

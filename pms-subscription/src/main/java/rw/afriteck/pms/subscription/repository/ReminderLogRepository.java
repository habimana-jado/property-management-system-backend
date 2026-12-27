package rw.afriteck.pms.subscription.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import rw.afriteck.pms.subscription.model.ReminderLog;

import java.util.UUID;

public interface ReminderLogRepository extends JpaRepository<ReminderLog, UUID> {
    boolean existsBySubscriptionIdAndReminderKey(UUID subscriptionId, String reminderKey);
}

package rw.afriteck.pms.subscription.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import rw.afriteck.pms.common.notification.EmailRequest;
import rw.afriteck.pms.common.notification.NotificationService;
import rw.afriteck.pms.common.tenant.HotelDirectory;
import rw.afriteck.pms.subscription.config.SubscriptionProperties;
import rw.afriteck.pms.subscription.model.ReminderLog;
import rw.afriteck.pms.subscription.model.Subscription;
import rw.afriteck.pms.subscription.model.SubscriptionStatus;
import rw.afriteck.pms.subscription.repository.ReminderLogRepository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Emails the hotel about its subscription at the right moments, each reminder once per period. */
@Component
public class ReminderSender {

    private static final Logger log = LoggerFactory.getLogger(ReminderSender.class);

    /** One reminder that is due: a key (unique per period) and the email template. */
    public record Due(String key, String template) {}

    private final ReminderLogRepository reminders;
    private final ObjectProvider<NotificationService> notifications;
    private final ObjectProvider<HotelDirectory> hotels;
    private final SubscriptionProperties props;

    public ReminderSender(ReminderLogRepository reminders, ObjectProvider<NotificationService> notifications,
                          ObjectProvider<HotelDirectory> hotels, SubscriptionProperties props) {
        this.reminders = reminders;
        this.notifications = notifications;
        this.hotels = hotels;
        this.props = props;
    }

    /** Which reminders are due today: 7, 3, 1 days before the end and on the last day; then one message per stage. */
    static List<Due> dueReminders(Subscription s, SubscriptionStatus status, long daysLeft) {
        List<Due> due = new ArrayList<>();
        if (s.isComplimentary() || status == SubscriptionStatus.CANCELLED) {
            return due;
        }
        String period = s.getPeriodEnd().toString();
        switch (status) {
            case TRIAL, ACTIVE -> {
                if (daysLeft == 7 || daysLeft == 3 || daysLeft == 1 || daysLeft == 0) {
                    due.add(new Due("END-" + daysLeft + ":" + period, "subscription-reminder"));
                }
            }
            case PAST_DUE -> due.add(new Due("PASTDUE:" + period, "subscription-pastdue"));
            case READ_ONLY -> due.add(new Due("READONLY:" + period, "subscription-readonly"));
            case SUSPENDED -> due.add(new Due("SUSPENDED:" + period, "subscription-suspended"));
            default -> { }
        }
        return due;
    }

    /** Queues what is due for this subscription and remembers it. Never throws: a reminder must not stop the daily job. */
    public void sendDue(Subscription s, SubscriptionStatus status, long daysLeft) {
        NotificationService notificationService = notifications.getIfAvailable();
        HotelDirectory directory = hotels.getIfAvailable();
        if (notificationService == null || directory == null) {
            return;
        }
        for (Due d : dueReminders(s, status, daysLeft)) {
            try {
                if (reminders.existsBySubscriptionIdAndReminderKey(s.getId(), d.key())) continue;
                String to = directory.contactEmailOf(s.getHotelId());
                if (to == null || to.isBlank()) continue;
                notificationService.queueEmail(new EmailRequest(to, d.template(), Map.of(
                        "hotelName", String.valueOf(directory.hotelNameOf(s.getHotelId())),
                        "planName", s.getPlan().getName(),
                        "kind", s.isEverPaid() ? "subscription" : "trial",
                        "days", String.valueOf(Math.abs(daysLeft)),
                        "when", daysLeft <= 0 ? "today" : daysLeft == 1 ? "tomorrow" : "in " + daysLeft + " days",
                        "endDate", s.getPeriodEnd().toString(),
                        "graceEnd", s.getPeriodEnd().plusDays(props.getGraceDays()).toString(),
                        "readOnlyEnd", s.getPeriodEnd().plusDays((long) props.getGraceDays() + props.getReadOnlyDays()).toString()),
                        "en", s.getHotelId()));
                ReminderLog l = new ReminderLog();
                l.setSubscriptionId(s.getId());
                l.setReminderKey(d.key());
                l.setSentAt(Instant.now());
                reminders.save(l);
            } catch (RuntimeException e) {
                log.warn("Subscription reminder {} for hotel {} not queued: {}", d.key(), s.getHotelId(), e.getMessage());
            }
        }
    }
}

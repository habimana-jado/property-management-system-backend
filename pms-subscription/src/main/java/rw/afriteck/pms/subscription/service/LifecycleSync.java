package rw.afriteck.pms.subscription.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rw.afriteck.pms.common.time.BusinessCalendar;
import rw.afriteck.pms.subscription.config.SubscriptionProperties;
import rw.afriteck.pms.subscription.model.Subscription;
import rw.afriteck.pms.subscription.repository.SubscriptionRepository;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/** Brings one subscription up to date: its stored status, then its reminders. One short transaction per subscription. */
@Component
@RequiredArgsConstructor
class LifecycleSync {

    private final SubscriptionRepository subscriptions;
    private final SubscriptionServiceImpl service;
    private final ReminderSender reminders;
    private final SubscriptionProperties props;
    private final BusinessCalendar calendar;

    @Transactional
    public void syncOne(UUID subscriptionId) {
        Subscription s = subscriptions.findById(subscriptionId).orElse(null);
        if (s == null) return;
        LocalDate today = LocalDate.now(calendar.zone());
        var status = SubscriptionRules.statusOn(s, today, props.getGraceDays(), props.getReadOnlyDays());
        if (status != s.getStatus()) {
            service.refreshStatus(s);
        }
        reminders.sendDue(s, status, ChronoUnit.DAYS.between(today, s.getPeriodEnd()));
        service.evict(s.getHotelId());
    }
}

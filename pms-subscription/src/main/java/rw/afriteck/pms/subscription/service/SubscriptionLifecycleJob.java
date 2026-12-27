package rw.afriteck.pms.subscription.service;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Page;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import rw.afriteck.pms.subscription.model.Subscription;
import rw.afriteck.pms.subscription.repository.SubscriptionRepository;

/**
 * Once a day (and once at startup, to catch up after downtime) refreshes every subscription's stored status and sends
 * the reminders that are due. Access never waits for this job: it is computed from the dates.
 */
@Component
@RequiredArgsConstructor
class SubscriptionLifecycleJob {

    private static final Logger log = LoggerFactory.getLogger(SubscriptionLifecycleJob.class);

    private final SubscriptionRepository subscriptions;
    private final LifecycleSync sync;

    @Scheduled(cron = "0 15 2 * * *", zone = "${pms.time-zone:}")
    void daily() {
        runAll();
    }

    @EventListener(ApplicationReadyEvent.class)
    void atStartup() {
        runAll();
    }

    void runAll() {
        int done = 0;
        Page<Subscription> page;
        int number = 0;
        do {
            page = subscriptions.findAll(PageRequest.of(number++, 200));
            for (Subscription s : page) {
                try {
                    sync.syncOne(s.getId());
                    done++;
                } catch (RuntimeException e) {
                    log.warn("Subscription {} could not be refreshed: {}", s.getId(), e.getMessage());
                }
            }
        } while (page.hasNext());
        log.info("Subscriptions refreshed: {}", done);
    }
}

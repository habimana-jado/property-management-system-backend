package rw.afriteck.pms.notification.outbox;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/** Deletes old sent and failed messages once a night. */
@Component
@RequiredArgsConstructor
class OutboxCleanup {

    private static final Logger log = LoggerFactory.getLogger(OutboxCleanup.class);

    private final OutboxStore store;

    @Scheduled(cron = "0 30 3 * * *")
    void purge() {
        int removed = store.purge(Instant.now());
        if (removed > 0) {
            log.info("Removed {} old messages from the email outbox", removed);
        }
    }
}

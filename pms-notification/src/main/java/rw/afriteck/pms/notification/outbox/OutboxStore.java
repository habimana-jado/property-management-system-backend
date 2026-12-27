package rw.afriteck.pms.notification.outbox;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rw.afriteck.pms.notification.config.NotificationProperties;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The database side of sending: which messages to take, and what happens to them afterwards. Each method is one
 * short transaction; the actual sending happens outside any transaction (see OutboxDispatcher).
 */
@Component
@RequiredArgsConstructor
public class OutboxStore {

    /** Minutes to wait before attempt 2, 3, 4...; the last value repeats. */
    static final int[] BACKOFF_MINUTES = {1, 5, 15, 60, 360};

    private final OutboxRepository outbox;
    private final NotificationProperties props;

    /** What the sender needs, copied out of the entity so it can be used after the transaction ended. */
    public record Job(UUID id, String to, String templateCode, String locale, Map<String, String> params) {}

    /**
     * Takes the messages that are due, within today's sending limit, marks them SENDING and counts the attempt.
     * Messages stuck in SENDING by a stopped server are put back first.
     */
    @Transactional
    public List<Job> claimDue(Instant now) {
        for (OutboxMessage stuck : outbox.findStuck(now.minus(Duration.ofMinutes(props.getStuckMinutes())))) {
            stuck.setStatus(OutboxStatus.PENDING);
            stuck.setNextAttemptAt(now);
            stuck.setUpdatedAt(now);
        }
        Instant startOfDay = LocalDate.ofInstant(now, ZoneId.systemDefault()).atStartOfDay(ZoneId.systemDefault()).toInstant();
        long usedToday = outbox.countSentOrSendingSince(startOfDay);
        int room = (int) Math.min(props.getBatchSize(), Math.max(0, props.getDailyLimit() - usedToday));
        if (room == 0) {
            return List.of();                                              // today's limit is used up: wait for tomorrow
        }
        List<Job> jobs = new ArrayList<>();
        for (OutboxMessage m : outbox.claimDue(now, PageRequest.of(0, room))) {
            m.setStatus(OutboxStatus.SENDING);
            m.setAttempts(m.getAttempts() + 1);
            m.setUpdatedAt(now);
            jobs.add(new Job(m.getId(), m.getRecipient(), m.getTemplateCode(), m.getLocale(), new HashMap<>(m.getParams())));
        }
        return jobs;
    }

    /** Marks the message sent and deletes its parameters (they may hold one-time links). */
    @Transactional
    public void markSent(UUID id, Instant now) {
        outbox.findById(id).ifPresent(m -> {
            m.setStatus(OutboxStatus.SENT);
            m.setSentAt(now);
            m.setUpdatedAt(now);
            m.setLastError(null);
            m.getParams().clear();
        });
    }

    /** A failed attempt: try again later with a growing delay, or give up after the allowed number of attempts. */
    @Transactional
    public void markFailed(UUID id, String error, Instant now) {
        outbox.findById(id).ifPresent(m -> {
            m.setLastError(error == null ? "unknown error" : error.substring(0, Math.min(error.length(), 500)));
            m.setUpdatedAt(now);
            if (m.getAttempts() >= props.getMaxAttempts()) {
                m.setStatus(OutboxStatus.FAILED);
                m.getParams().clear();                                     // nothing will retry, so nothing needs the links
            } else {
                m.setStatus(OutboxStatus.PENDING);
                int step = Math.min(m.getAttempts() - 1, BACKOFF_MINUTES.length - 1);
                m.setNextAttemptAt(now.plus(Duration.ofMinutes(BACKOFF_MINUTES[Math.max(step, 0)])));
            }
        });
    }

    /** Removes old finished messages. */
    @Transactional
    public int purge(Instant now) {
        return outbox.deleteFinishedBefore(now.minus(Duration.ofDays(props.getRetentionDays())));
    }
}

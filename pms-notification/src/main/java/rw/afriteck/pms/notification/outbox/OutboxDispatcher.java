package rw.afriteck.pms.notification.outbox;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import rw.afriteck.pms.notification.email.EmailSender;
import rw.afriteck.pms.notification.email.EmailTemplates;
import rw.afriteck.pms.notification.email.RenderedEmail;

import java.time.Instant;
import java.util.List;

/**
 * Sends queued messages in the background. Taking messages and recording the outcome are short database
 * transactions (OutboxStore); the SMTP call itself happens outside any transaction, so a slow mail server never
 * holds a database connection open.
 */
@Component
@RequiredArgsConstructor
public class OutboxDispatcher {

    private static final Logger log = LoggerFactory.getLogger(OutboxDispatcher.class);

    private final OutboxStore store;
    private final EmailTemplates templates;
    private final EmailSender sender;

    @Scheduled(initialDelayString = "${pms.mail.initial-delay-ms:20000}", fixedDelayString = "${pms.mail.poll-ms:15000}")
    public void run() {
        dispatchDue(Instant.now());
    }

    /** One pass: send what is due. Returns how many messages were taken (for tests and logs). */
    public int dispatchDue(Instant now) {
        List<OutboxStore.Job> jobs = store.claimDue(now);
        for (OutboxStore.Job job : jobs) {
            try {
                RenderedEmail email = templates.render(job.templateCode(), job.locale(), job.params());
                sender.send(job.to(), email);
                store.markSent(job.id(), Instant.now());
            } catch (RuntimeException e) {
                log.warn("Email {} to {} failed: {}", job.id(), job.to(), e.getMessage());
                store.markFailed(job.id(), e.getMessage(), Instant.now());
            }
        }
        return jobs.size();
    }
}

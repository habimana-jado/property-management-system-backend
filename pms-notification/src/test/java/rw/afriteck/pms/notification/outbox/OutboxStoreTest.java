package rw.afriteck.pms.notification.outbox;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import rw.afriteck.pms.notification.config.NotificationProperties;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxStoreTest {

    @Mock OutboxRepository outbox;
    @Spy NotificationProperties props = new NotificationProperties();
    @InjectMocks OutboxStore store;

    private final Instant now = Instant.parse("2027-03-10T10:00:00Z");

    private OutboxMessage message(int attempts) {
        OutboxMessage m = new OutboxMessage();
        m.setId(UUID.randomUUID());
        m.setRecipient("a@b.com");
        m.setTemplateCode("test");
        m.setLocale("en");
        m.setAttempts(attempts);
        m.setStatus(OutboxStatus.SENDING);
        m.getParams().put("link", "https://x/one-time");
        return m;
    }

    @BeforeEach
    void defaults() {
        props.setBatchSize(20);
        props.setDailyLimit(400);
        props.setMaxAttempts(3);
    }

    @Test
    void claimingMarksMessagesSendingAndCountsTheAttempt() {
        OutboxMessage m = message(0);
        m.setStatus(OutboxStatus.PENDING);
        when(outbox.findStuck(any())).thenReturn(List.of());
        when(outbox.countSentOrSendingSince(any())).thenReturn(0L);
        when(outbox.claimDue(any(), any())).thenReturn(List.of(m));

        List<OutboxStore.Job> jobs = store.claimDue(now);

        assertThat(jobs).hasSize(1);
        assertThat(jobs.get(0).params()).containsEntry("link", "https://x/one-time");
        assertThat(m.getStatus()).isEqualTo(OutboxStatus.SENDING);
        assertThat(m.getAttempts()).isEqualTo(1);
    }

    @Test
    void nothingIsClaimedOnceTodaysLimitIsUsedUp() {
        props.setDailyLimit(10);
        when(outbox.findStuck(any())).thenReturn(List.of());
        when(outbox.countSentOrSendingSince(any())).thenReturn(10L);

        assertThat(store.claimDue(now)).isEmpty();
    }

    @Test
    void messagesStuckInSendingAreMadeDueAgain() {
        OutboxMessage stuck = message(1);
        when(outbox.findStuck(any())).thenReturn(List.of(stuck));
        when(outbox.countSentOrSendingSince(any())).thenReturn(0L);
        when(outbox.claimDue(any(), any())).thenReturn(List.of());

        store.claimDue(now);

        assertThat(stuck.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(stuck.getNextAttemptAt()).isEqualTo(now);
    }

    @Test
    void sendingSuccessfullyMarksSentAndDeletesTheParameters() {
        OutboxMessage m = message(1);
        when(outbox.findById(m.getId())).thenReturn(Optional.of(m));

        store.markSent(m.getId(), now);

        assertThat(m.getStatus()).isEqualTo(OutboxStatus.SENT);
        assertThat(m.getSentAt()).isEqualTo(now);
        assertThat(m.getParams()).isEmpty();
    }

    @Test
    void aFailedAttemptIsRetriedLaterWithAGrowingDelay() {
        OutboxMessage first = message(1);
        OutboxMessage second = message(2);
        when(outbox.findById(first.getId())).thenReturn(Optional.of(first));
        when(outbox.findById(second.getId())).thenReturn(Optional.of(second));

        store.markFailed(first.getId(), "smtp down", now);
        store.markFailed(second.getId(), "smtp down", now);

        assertThat(first.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(first.getNextAttemptAt()).isEqualTo(now.plus(Duration.ofMinutes(1)));
        assertThat(second.getNextAttemptAt()).isEqualTo(now.plus(Duration.ofMinutes(5)));
        assertThat(first.getLastError()).isEqualTo("smtp down");
        assertThat(first.getParams()).isNotEmpty();                                   // still needed for the retry
    }

    @Test
    void afterTheLastAllowedAttemptTheMessageFailsForGoodAndItsLinksAreDeleted() {
        OutboxMessage last = message(3);
        when(outbox.findById(last.getId())).thenReturn(Optional.of(last));

        store.markFailed(last.getId(), "rejected", now);

        assertThat(last.getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(last.getParams()).isEmpty();
    }
}

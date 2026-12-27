package rw.afriteck.pms.notification.outbox;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rw.afriteck.pms.notification.email.EmailSender;
import rw.afriteck.pms.notification.email.EmailTemplates;
import rw.afriteck.pms.notification.email.RenderedEmail;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxDispatcherTest {

    @Mock OutboxStore store;
    @Mock EmailTemplates templates;
    @Mock EmailSender sender;
    @InjectMocks OutboxDispatcher dispatcher;

    private final Instant now = Instant.parse("2027-03-10T10:00:00Z");
    private final RenderedEmail mail = new RenderedEmail("Subject", "<p>x</p>", "x");

    private OutboxStore.Job job() {
        return new OutboxStore.Job(UUID.randomUUID(), "a@b.com", "test", "en", Map.of("recipient", "a@b.com"));
    }

    @Test
    void aMessageThatIsSentIsMarkedSent() {
        OutboxStore.Job job = job();
        when(store.claimDue(now)).thenReturn(List.of(job));
        when(templates.render("test", "en", job.params())).thenReturn(mail);

        assertThat(dispatcher.dispatchDue(now)).isEqualTo(1);

        verify(sender).send("a@b.com", mail);
        verify(store).markSent(eq(job.id()), any());
        verify(store, never()).markFailed(any(), any(), any());
    }

    @Test
    void aSendingFailureIsRecordedAndDoesNotStopTheOtherMessages() {
        OutboxStore.Job bad = job();
        OutboxStore.Job good = job();
        when(store.claimDue(now)).thenReturn(List.of(bad, good));
        when(templates.render(any(), any(), any())).thenReturn(mail);
        // first call fails, second succeeds
        doThrow(new IllegalStateException("smtp down")).doNothing()
                .when(sender).send("a@b.com", mail);

        dispatcher.dispatchDue(now);

        verify(store).markFailed(eq(bad.id()), eq("smtp down"), any());
        verify(store).markSent(eq(good.id()), any());
        verify(store, never()).markSent(eq(bad.id()), any());
    }

    @Test
    void nothingDueMeansNothingSent() {
        when(store.claimDue(now)).thenReturn(List.of());

        assertThat(dispatcher.dispatchDue(now)).isZero();
        verify(sender, never()).send(any(), any());
    }
}

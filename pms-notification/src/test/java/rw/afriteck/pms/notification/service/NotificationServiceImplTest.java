package rw.afriteck.pms.notification.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.notification.EmailRequest;
import rw.afriteck.pms.notification.email.EmailTemplates;
import rw.afriteck.pms.notification.outbox.OutboxMessage;
import rw.afriteck.pms.notification.outbox.OutboxRepository;
import rw.afriteck.pms.notification.outbox.OutboxStatus;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock OutboxRepository outbox;
    @Mock EmailTemplates templates;
    @InjectMocks NotificationServiceImpl service;

    @Test
    void aValidRequestIsQueuedAsPendingWithItsValues() {
        when(templates.exists("test", "en")).thenReturn(true);
        when(outbox.save(any())).thenAnswer(i -> { OutboxMessage m = i.getArgument(0); m.setId(UUID.randomUUID()); return m; });

        UUID id = service.queueEmail(EmailRequest.of("  Anna@Example.com ", "test", Map.of("recipient", "Anna")));

        ArgumentCaptor<OutboxMessage> saved = ArgumentCaptor.forClass(OutboxMessage.class);
        verify(outbox).save(saved.capture());
        assertThat(id).isNotNull();
        assertThat(saved.getValue().getRecipient()).isEqualTo("Anna@Example.com");
        assertThat(saved.getValue().getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(saved.getValue().getParams()).containsEntry("recipient", "Anna");
        assertThat(saved.getValue().getLocale()).isEqualTo("en");
    }

    @Test
    void anInvalidAddressIsRefusedBeforeAnythingIsSaved() {
        for (String bad : new String[]{null, "", "no-at-sign", "a@b", "two@@x.com", "a b@x.com", "x@y.com, z@y.com"}) {
            assertThatThrownBy(() -> service.queueEmail(EmailRequest.of(bad, "test", Map.of())))
                    .as(String.valueOf(bad)).isInstanceOf(BusinessRuleViolationException.class);
        }
        verify(outbox, never()).save(any());
    }

    @Test
    void anUnknownTemplateIsRefused() {
        when(templates.exists("ghost", "en")).thenReturn(false);

        assertThatThrownBy(() -> service.queueEmail(EmailRequest.of("a@b.com", "ghost", Map.of())))
                .isInstanceOf(BusinessRuleViolationException.class);
        verify(outbox, never()).save(any());
    }
}

package rw.afriteck.pms.notification.web;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import rw.afriteck.pms.common.notification.EmailRequest;
import rw.afriteck.pms.common.notification.NotificationService;
import rw.afriteck.pms.common.security.PlatformPermissions;
import rw.afriteck.pms.notification.outbox.OutboxMessage;
import rw.afriteck.pms.notification.outbox.OutboxRepository;
import rw.afriteck.pms.notification.outbox.OutboxStatus;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Operator tools to check the email setup: send a test message and see what the outbox is doing. */
@RestController
@RequestMapping("/api/v1/pms/platform/notifications")
@RequiredArgsConstructor
class NotificationAdminController {

    private final NotificationService notifications;
    private final OutboxRepository outbox;

    record TestEmailRequest(String to) {}

    record OutboxEntry(UUID id, String recipient, String template, OutboxStatus status, int attempts, String lastError,
                       Instant createdAt, Instant sentAt) {}

    @PostMapping("/test")
    @PreAuthorize(PlatformPermissions.Has.MANAGE_OPERATORS)
    ResponseEntity<Map<String, UUID>> sendTest(@RequestBody TestEmailRequest request) {
        UUID id = notifications.queueEmail(EmailRequest.of(request.to(), "test", Map.of("recipient", request.to())));
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of("id", id));
    }

    @GetMapping("/outbox")
    @PreAuthorize(PlatformPermissions.Has.MANAGE_OPERATORS)
    List<OutboxEntry> latest(@RequestParam(required = false) OutboxStatus status) {
        List<OutboxMessage> rows = status == null ? outbox.findTop50ByOrderByCreatedAtDesc()
                : outbox.findTop50ByStatusOrderByCreatedAtDesc(status);
        return rows.stream().map(m -> new OutboxEntry(m.getId(), m.getRecipient(), m.getTemplateCode(), m.getStatus(),
                m.getAttempts(), m.getLastError(), m.getCreatedAt(), m.getSentAt())).toList();
    }
}

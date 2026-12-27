package rw.afriteck.pms.notification.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.notification.EmailRequest;
import rw.afriteck.pms.common.notification.NotificationService;
import rw.afriteck.pms.notification.email.EmailTemplates;
import rw.afriteck.pms.notification.outbox.OutboxMessage;
import rw.afriteck.pms.notification.outbox.OutboxRepository;

import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

    /** Deliberately plain: one address, no display name, no spaces, no list. The mail server has the last word. */
    private static final Pattern ADDRESS = Pattern.compile("^[A-Za-z0-9._%+'-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)+$");

    private final OutboxRepository outbox;
    private final EmailTemplates templates;

    @Override
    @Transactional
    public UUID queueEmail(EmailRequest request) {
        String to = request.to() == null ? "" : request.to().trim();
        if (to.length() > 254 || !ADDRESS.matcher(to).matches()) {
            throw new BusinessRuleViolationException("INVALID_EMAIL_ADDRESS", "Enter a valid email address");
        }
        if (!templates.exists(request.templateCode(), request.locale())) {
            throw new BusinessRuleViolationException("UNKNOWN_EMAIL_TEMPLATE", "No email template named " + request.templateCode());
        }
        Instant now = Instant.now();
        OutboxMessage m = new OutboxMessage();
        m.setHotelId(request.hotelId());
        m.setRecipient(to);
        m.setTemplateCode(request.templateCode());
        m.setLocale(request.locale());
        m.setNextAttemptAt(now);
        m.setCreatedAt(now);
        m.setUpdatedAt(now);
        m.getParams().putAll(request.model());
        return outbox.save(m).getId();
    }
}

package rw.afriteck.pms.common.notification;

import java.util.UUID;

/**
 * Port for sending messages to people (implemented in pms-notification). A message is queued and sent in the
 * background, and retried when sending fails, so the caller never waits for, or fails because of, the mail server.
 * Other modules depend on this interface only.
 */
public interface NotificationService {

    /**
     * Queues an email.
     *
     * @return the id of the queued message
     * @throws rw.afriteck.pms.common.exception.BusinessRuleViolationException if the address is not valid or the template does not exist
     */
    UUID queueEmail(EmailRequest request);
}

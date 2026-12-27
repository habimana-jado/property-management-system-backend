package rw.afriteck.pms.notification.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Used while sending is switched off: the message is written to the log instead (development only). */
public class LogOnlyEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(LogOnlyEmailSender.class);

    @Override
    public void send(String to, RenderedEmail email) {
        log.info("EMAIL (not sent, pms.mail.enabled is false) to={} subject={}\n{}", to, email.subject(), email.text());
    }
}

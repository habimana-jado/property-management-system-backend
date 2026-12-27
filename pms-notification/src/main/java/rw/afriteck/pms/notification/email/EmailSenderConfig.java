package rw.afriteck.pms.notification.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import rw.afriteck.pms.notification.config.NotificationProperties;

@Configuration
class EmailSenderConfig {

    private static final Logger log = LoggerFactory.getLogger(EmailSenderConfig.class);

    /** SMTP when switched on and configured, otherwise the log-only sender; the startup log says which. */
    @Bean
    EmailSender emailSender(NotificationProperties props, ObjectProvider<JavaMailSender> mailSender) {
        JavaMailSender smtp = mailSender.getIfAvailable();
        if (props.isEnabled() && smtp != null && !props.getFrom().isBlank()) {
            log.info("Email: sending through SMTP as {} <{}>", props.getFromName(), props.getFrom());
            return new SmtpEmailSender(smtp, props);
        }
        log.warn("Email: NOT sending (enabled={}, SMTP configured={}, from set={}); messages are only logged",
                props.isEnabled(), smtp != null, !props.getFrom().isBlank());
        return new LogOnlyEmailSender();
    }
}

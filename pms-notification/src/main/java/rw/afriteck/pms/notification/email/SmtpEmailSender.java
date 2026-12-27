package rw.afriteck.pms.notification.email;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import rw.afriteck.pms.notification.config.NotificationProperties;

import java.io.UnsupportedEncodingException;

/** Sends through the SMTP server configured under spring.mail.* (a Gmail account at first, your own domain later). */
public class SmtpEmailSender implements EmailSender {

    private final JavaMailSender mailSender;
    private final NotificationProperties props;

    public SmtpEmailSender(JavaMailSender mailSender, NotificationProperties props) {
        this.mailSender = mailSender;
        this.props = props;
    }

    @Override
    public void send(String to, RenderedEmail email) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(props.getFrom(), props.getFromName());
            helper.setTo(to);
            helper.setSubject(email.subject());
            helper.setText(email.text(), email.html());
            message.setHeader("Auto-Submitted", "auto-generated");        // this is a system message, not a person writing
            mailSender.send(message);
        } catch (MessagingException | UnsupportedEncodingException | MailException e) {
            throw new IllegalStateException("Email could not be sent: " + e.getMessage(), e);
        }
    }
}

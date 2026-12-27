package rw.afriteck.pms.notification;

import org.junit.jupiter.api.Test;
import rw.afriteck.pms.notification.email.LogOnlyEmailSender;
import rw.afriteck.pms.notification.email.RenderedEmail;

import static org.assertj.core.api.Assertions.assertThatCode;

class LogOnlyEmailSenderTest {

    @Test
    void loggingAMessageNeverFails() {
        assertThatCode(() -> new LogOnlyEmailSender().send("a@b.com", new RenderedEmail("S", "<p>h</p>", "t")))
                .doesNotThrowAnyException();
    }
}

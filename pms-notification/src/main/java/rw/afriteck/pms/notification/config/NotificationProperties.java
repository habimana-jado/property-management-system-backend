package rw.afriteck.pms.notification.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings under {@code pms.mail}. Nothing is sent until {@code enabled} is true and the SMTP settings
 * ({@code spring.mail.*}) are present; until then messages are only written to the log (handy in development).
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "pms.mail")
public class NotificationProperties {

    /** Send through SMTP (true) or only log the message (false). */
    private boolean enabled = false;
    /** The sender address. For Gmail this must be the authenticated Gmail account. */
    private String from = "";
    private String fromName = "PMS";
    /** Shown in emails and subjects. */
    private String productName = "PMS";
    /** Where customers write for help; shown in every email footer when set. */
    private String supportAddress = "";
    /** Messages sent per day at most (a personal Gmail account allows only a few hundred recipients a day). */
    private int dailyLimit = 400;
    /** How many messages one run sends at most. */
    private int batchSize = 20;
    /** Give up after this many attempts. */
    private int maxAttempts = 6;
    /** A message stuck in SENDING for longer than this (the server stopped mid-send) is tried again. */
    private int stuckMinutes = 15;
    /** Sent and failed messages are kept this many days, then deleted. */
    private int retentionDays = 30;
}

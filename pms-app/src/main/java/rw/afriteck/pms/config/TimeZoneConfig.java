package rw.afriteck.pms.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.time.ZoneId;
import java.util.TimeZone;

/**
 * The server's business time zone: set {@code pms.time-zone} (environment variable PMS_TIME_ZONE, e.g. Africa/Kigali).
 * "Today", the business-day start and every date and time shown on screen follow it. Left empty, the server's own time
 * zone is used. Timestamps are stored as instants, so changing the zone never changes stored data, only how it is read.
 */
@Configuration
class TimeZoneConfig {

    private static final Logger log = LoggerFactory.getLogger(TimeZoneConfig.class);

    private final String timeZone;

    TimeZoneConfig(@Value("${pms.time-zone:}") String timeZone) {
        this.timeZone = timeZone;
    }

    @PostConstruct
    void apply() {
        if (timeZone == null || timeZone.isBlank()) {
            log.info("Business time zone: server default ({})", ZoneId.systemDefault());
            return;
        }
        ZoneId zone = ZoneId.of(timeZone.trim());                   // fails fast on a typo
        TimeZone.setDefault(TimeZone.getTimeZone(zone));
        log.info("Business time zone set to {}", zone);
    }
}

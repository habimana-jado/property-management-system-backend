package rw.afriteck.pms.common.time;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import rw.afriteck.pms.common.tenant.HotelDirectory;
import rw.afriteck.pms.common.tenant.TenantContext;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

/**
 * "Today" for a business. A business day does not have to start at midnight: each hotel sets the time its day starts
 * (default 00:00), and a bar that closes at 2am can start its day at 05:00 so the late hours stay with the right day.
 * The time zone is one setting for the server, {@code pms.time-zone} (environment variable PMS_TIME_ZONE); when it is
 * not set the server's own zone is used.
 * <p>
 * The hotel's day start comes from {@link HotelDirectory}; without a tenant (or without a hotel registry, as in some
 * module tests) the day starts at midnight.
 */
@Component
public class BusinessCalendar {

    private final ZoneId zone;
    private final ObjectProvider<HotelDirectory> hotels;

    public BusinessCalendar(@Value("${pms.time-zone:}") String timeZone, ObjectProvider<HotelDirectory> hotels) {
        this.zone = timeZone == null || timeZone.isBlank() ? ZoneId.systemDefault() : ZoneId.of(timeZone.trim());
        this.hotels = hotels;
    }

    public ZoneId zone() {
        return zone;
    }

    /** When the current hotel's business day starts. */
    public LocalTime dayStart() {
        HotelDirectory directory = hotels.getIfAvailable();
        if (directory == null || TenantContext.get().isEmpty()) {
            return LocalTime.MIDNIGHT;
        }
        LocalTime start = directory.businessDayStart(TenantContext.require());
        return start == null ? LocalTime.MIDNIGHT : start;
    }

    /** The business day that is running now. */
    public DayWindow today() {
        return containing(Instant.now());
    }

    public DayWindow containing(Instant at) {
        return containing(at, dayStart(), zone);
    }

    /** The business day with this date (the day that STARTS on that date at the day-start time). */
    public DayWindow of(LocalDate date) {
        return of(date, dayStart(), zone);
    }

    /** The business day that contains the instant: before the day-start time it still belongs to the previous date. */
    public static DayWindow containing(Instant at, LocalTime dayStart, ZoneId zone) {
        var local = at.atZone(zone);
        LocalDate date = local.toLocalTime().isBefore(dayStart) ? local.toLocalDate().minusDays(1) : local.toLocalDate();
        return of(date, dayStart, zone);
    }

    public static DayWindow of(LocalDate date, LocalTime dayStart, ZoneId zone) {
        Instant from = date.atTime(dayStart).atZone(zone).toInstant();
        Instant to = date.plusDays(1).atTime(dayStart).atZone(zone).toInstant();
        return new DayWindow(date, from, to);
    }
}

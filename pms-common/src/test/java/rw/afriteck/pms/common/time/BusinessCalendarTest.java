package rw.afriteck.pms.common.time;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessCalendarTest {

    private static final ZoneId KIGALI = ZoneId.of("Africa/Kigali");          // UTC+2, no daylight saving

    private static Instant at(String localDateTime) {
        return java.time.LocalDateTime.parse(localDateTime).atZone(KIGALI).toInstant();
    }

    @Test
    void aMidnightDayIsTheCalendarDay() {
        DayWindow w = BusinessCalendar.containing(at("2027-03-10T15:30:00"), LocalTime.MIDNIGHT, KIGALI);

        assertThat(w.date()).isEqualTo(LocalDate.parse("2027-03-10"));
        assertThat(w.from()).isEqualTo(at("2027-03-10T00:00:00"));
        assertThat(w.to()).isEqualTo(at("2027-03-11T00:00:00"));
    }

    @Test
    void theZoneDecidesWhereMidnightIs() {
        // 23:30 UTC on the 9th is 01:30 on the 10th in Kigali
        Instant lateUtc = Instant.parse("2027-03-09T23:30:00Z");

        assertThat(BusinessCalendar.containing(lateUtc, LocalTime.MIDNIGHT, KIGALI).date()).isEqualTo(LocalDate.parse("2027-03-10"));
        assertThat(BusinessCalendar.containing(lateUtc, LocalTime.MIDNIGHT, ZoneId.of("UTC")).date()).isEqualTo(LocalDate.parse("2027-03-09"));
    }

    @Test
    void hoursBeforeTheDayStartBelongToThePreviousDay() {
        LocalTime five = LocalTime.of(5, 0);

        DayWindow lateNight = BusinessCalendar.containing(at("2027-03-10T01:45:00"), five, KIGALI);
        DayWindow morning = BusinessCalendar.containing(at("2027-03-10T05:00:00"), five, KIGALI);

        assertThat(lateNight.date()).isEqualTo(LocalDate.parse("2027-03-09"));
        assertThat(lateNight.from()).isEqualTo(at("2027-03-09T05:00:00"));
        assertThat(lateNight.to()).isEqualTo(at("2027-03-10T05:00:00"));
        assertThat(morning.date()).isEqualTo(LocalDate.parse("2027-03-10"));        // exactly at the start: the new day
    }

    @Test
    void consecutiveDaysShareTheirBoundaryAndNeverOverlap() {
        LocalTime five = LocalTime.of(5, 0);

        DayWindow monday = BusinessCalendar.of(LocalDate.parse("2027-03-08"), five, KIGALI);
        DayWindow tuesday = BusinessCalendar.of(LocalDate.parse("2027-03-09"), five, KIGALI);

        assertThat(monday.to()).isEqualTo(tuesday.from());
    }
}

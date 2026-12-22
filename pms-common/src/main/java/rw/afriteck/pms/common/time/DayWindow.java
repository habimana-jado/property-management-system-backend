package rw.afriteck.pms.common.time;

import java.time.Instant;
import java.time.LocalDate;

/** One business day: its date and the half-open time range [from, to) it covers. */
public record DayWindow(LocalDate date, Instant from, Instant to) {}

package rw.afriteck.pms.web.stock;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Template helper: {@code ${@stockFmt.dateTime(row.postedAt())}}. Shows times in the server's time zone. */
@Component("stockFmt")
public class StockFmt {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public String dateTime(Instant t) {
        return t == null ? "-" : DATE_TIME.format(t.atZone(ZoneId.systemDefault()));
    }

    static Instant startOf(LocalDate d) {
        return d == null ? null : d.atStartOfDay(ZoneId.systemDefault()).toInstant();
    }

    /** Inclusive end date: the start of the next day. */
    static Instant endOf(LocalDate d) {
        return d == null ? null : d.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant();
    }
}

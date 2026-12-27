package rw.afriteck.pms.common.tenant;

import java.time.LocalTime;
import java.util.UUID;

public interface HotelDirectory {
    boolean isHotelActive(UUID hotelId);

    boolean branchBelongsToHotel(UUID branchId, UUID hotelId);

    String hotelCodeOf(UUID hotelId);

    String hotelNameOf(UUID hotelId);

    /** The hotel's contact email, where platform messages (reminders, receipts) are sent. */
    String contactEmailOf(UUID hotelId);

    /** The time of day the hotel's business day starts (00:00 unless the hotel changed it). */
    LocalTime businessDayStart(UUID hotelId);
}

package rw.afriteck.pms.property.dtos;

import rw.afriteck.pms.common.enums.ERecordStatus;

import java.time.LocalTime;
import java.util.UUID;

public record HotelResponse(
        UUID id,
        String hotelName,
        String hotelCode,
        String email,
        String websiteUrl,
        String logoUrl,
        String slogan,
        ERecordStatus status,
        LocalTime businessDayStart
) {}

package rw.afriteck.pms.property.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import rw.afriteck.pms.property.dtos.CreateHotelRequest;
import rw.afriteck.pms.property.dtos.HotelResponse;

import java.time.LocalTime;
import java.util.UUID;

public interface HotelService {

    HotelResponse create(CreateHotelRequest hotelRequest);

    HotelResponse update(UUID hotelId, CreateHotelRequest hotelRequest);

    HotelResponse findCurrent();

    HotelResponse updateCurrent(CreateHotelRequest request);

    /** Sets when the current hotel's business day starts (the time of day, e.g. 05:00). */
    HotelResponse updateBusinessDayStart(LocalTime dayStart);

    Page<HotelResponse> findAll(Pageable pageable);

    HotelResponse findOne(UUID hotelId);

    HotelResponse activate(UUID hotelId);

    HotelResponse deactivate(UUID hotelId);
}

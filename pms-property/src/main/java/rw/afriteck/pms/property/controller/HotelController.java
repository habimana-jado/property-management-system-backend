package rw.afriteck.pms.property.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import rw.afriteck.pms.common.security.PlatformPermissions;
import rw.afriteck.pms.property.dtos.CreateHotelRequest;
import rw.afriteck.pms.property.dtos.HotelBranchResponse;
import rw.afriteck.pms.property.dtos.HotelResponse;
import rw.afriteck.pms.property.security.HotelPermissions;
import rw.afriteck.pms.property.service.HotelBranchService;
import rw.afriteck.pms.property.service.HotelService;

import java.net.URI;
import java.time.LocalTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/pms/hotels")
@RequiredArgsConstructor
public class HotelController {
    private final HotelService hotelService;
    private final HotelBranchService hotelBranchService;

    @PostMapping
    @PreAuthorize(PlatformPermissions.Has.MANAGE_HOTELS)
    public ResponseEntity<HotelResponse> registerHotel(@Valid @RequestBody CreateHotelRequest hotelRequest){
        HotelResponse hotel = hotelService.create(hotelRequest);
        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(hotel.id())
                .toUri();
        return ResponseEntity.created(location).body(hotel);
    }

    @PutMapping("/{id}")
    @PreAuthorize(PlatformPermissions.Has.MANAGE_HOTELS)
    public ResponseEntity<HotelResponse> updateHotel(@PathVariable("id") UUID id, @Valid @RequestBody CreateHotelRequest hotelRequest){
        HotelResponse hotel = hotelService.update(id, hotelRequest);
        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(hotel.id())
                .toUri();
        return ResponseEntity.created(location).body(hotel);
    }

    @GetMapping("/current")
    @PreAuthorize(HotelPermissions.Has.PROFILE_VIEW)
    public ResponseEntity<HotelResponse> current() {
        return ResponseEntity.ok(hotelService.findCurrent());
    }

    @PutMapping("/current")
    @PreAuthorize(HotelPermissions.Has.PROFILE_MANAGE)
    public ResponseEntity<HotelResponse> updateCurrent(@Valid @RequestBody CreateHotelRequest request) {
        return ResponseEntity.ok(hotelService.updateCurrent(request));
    }

    /** Body: {"businessDayStart": "05:00"}. */
    @PutMapping("/current/business-day-start")
    @PreAuthorize(HotelPermissions.Has.PROFILE_MANAGE)
    public ResponseEntity<HotelResponse> updateBusinessDayStart(@RequestBody BusinessDayStartRequest request) {
        return ResponseEntity.ok(hotelService.updateBusinessDayStart(request.businessDayStart()));
    }

    public record BusinessDayStartRequest(@com.fasterxml.jackson.annotation.JsonFormat(pattern = "HH:mm") LocalTime businessDayStart) {}

    @GetMapping
    @PreAuthorize(PlatformPermissions.Has.VIEW_HOTELS)
    public ResponseEntity<Page<HotelResponse>> findAll(@PageableDefault(size = 20, sort = "id") Pageable pageable){
        return ResponseEntity.ok(hotelService.findAll(pageable));
    }

    @GetMapping("/{id}")
    @PreAuthorize(PlatformPermissions.Has.VIEW_HOTELS)
    public ResponseEntity<HotelResponse> findOne(@PathVariable("id")UUID id){
        return ResponseEntity.ok(hotelService.findOne(id));
    }

    @GetMapping("/{id}/hotel-branches")
    @PreAuthorize(HotelPermissions.Has.BRANCH_VIEW)
    public ResponseEntity<Page<HotelBranchResponse>> findHotelBranch(@PathVariable("id")UUID id, @PageableDefault(size = 20, sort = "id") Pageable pageable){
        return ResponseEntity.ok(hotelBranchService.findByHotelAndActive(id, pageable));
    }

    @PatchMapping("/{id}/activate")
    @PreAuthorize(PlatformPermissions.Has.MANAGE_HOTELS)
    public ResponseEntity<HotelResponse> activate(@PathVariable("id") UUID id){
        return ResponseEntity.ok(hotelService.activate(id));
    }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize(PlatformPermissions.Has.MANAGE_HOTELS)
    public ResponseEntity<HotelResponse> deactivate(@PathVariable("id") UUID id){
        return ResponseEntity.ok(hotelService.deactivate(id));
    }
}

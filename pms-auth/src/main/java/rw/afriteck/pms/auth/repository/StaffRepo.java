package rw.afriteck.pms.auth.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import rw.afriteck.pms.auth.model.Staff;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StaffRepo extends JpaRepository<Staff, UUID> {
    Optional<Staff> findByIdAndHotelId(UUID id, UUID hotelId);

    Page<Staff> findByHotelIdAndHotelBranchId(UUID hotelId, UUID hotelBranchId, Pageable pageable);

    List<Staff> findByHotelId(UUID hotelId);

    List<Staff> findByHotelIdAndHotelBranchId(UUID hotelId, UUID hotelBranchId);

    Optional<Staff> findByEmail(String email);
}

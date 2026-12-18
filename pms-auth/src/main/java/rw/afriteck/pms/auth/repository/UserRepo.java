package rw.afriteck.pms.auth.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import rw.afriteck.pms.auth.model.User;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepo extends JpaRepository<User, UUID> {
    Optional<User> findByUsername(String username);

    Optional<User> findByStaffId(UUID staffId);

    List<User> findByStaffIdIn(List<UUID> staffIds);

    boolean existsByRoles_Id(UUID roleId);

    /** Enabled accounts of one hotel that hold a system-defined role (the ADMIN role): used to never lock the hotel out. */
    @Query("select count(distinct u.id) from User u join u.roles r "
            + "where r.hotelId = :hotelId and r.systemDefined = true and u.enabled = true")
    long countEnabledWithSystemRole(@Param("hotelId") UUID hotelId);
}

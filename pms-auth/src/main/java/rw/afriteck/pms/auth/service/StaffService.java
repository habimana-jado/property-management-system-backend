package rw.afriteck.pms.auth.service;

import org.springframework.data.domain.Pageable;
import rw.afriteck.pms.auth.dtos.StaffRegistrationRequest;
import rw.afriteck.pms.auth.dtos.StaffResponse;
import rw.afriteck.pms.auth.dtos.TemporaryPasswordResponse;
import rw.afriteck.pms.auth.dtos.UpdateStaffProfileRequest;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface StaffService {

    StaffResponse registerStaff(StaffRegistrationRequest request);

    StaffResponse updateProfile(UUID staffId, UpdateStaffProfileRequest request);

    StaffResponse getStaff(UUID staffId);

    List<StaffResponse> findByHotelBranch(UUID hotelBranchId, Pageable pageable);

    TemporaryPasswordResponse resetPassword(UUID staffId);

    /**
     * Staff of the current hotel with their accounts. {@code hotelBranchId} null means every branch (and staff with no
     * branch); a branch-bound caller always gets their own branch only.
     */
    List<StaffResponse> listStaff(UUID hotelBranchId);

    /** Replaces the roles of a staff member. Refused for oneself, and for privileges the caller does not hold. */
    StaffResponse updateRoles(UUID staffId, Set<UUID> roleIds);

    /** Enables or disables the account. Refused for oneself and for the last enabled administrator. */
    StaffResponse setAccountEnabled(UUID staffId, boolean enabled);
}

package rw.afriteck.pms.web.staff;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
public class StaffProfileForm {
    @NotBlank @Size(max = 100)
    private String firstName;

    @NotBlank @Size(max = 100)
    private String lastName;

    @Size(max = 30)
    private String contactNumber;

    @Email @Size(max = 150)
    private String email;

    @Size(max = 100)
    private String position;

    @NotNull
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate hireDate;

    /** Empty = hotel-wide (no branch); only a hotel-wide account may choose that. */
    private UUID hotelBranchId;

    public void setFirstName(String v) { this.firstName = v == null ? null : v.trim(); }
    public void setLastName(String v) { this.lastName = v == null ? null : v.trim(); }
    public void setEmail(String v) { this.email = v == null || v.isBlank() ? null : v.trim(); }
    public void setContactNumber(String v) { this.contactNumber = v == null || v.isBlank() ? null : v.trim(); }
    public void setPosition(String v) { this.position = v == null || v.isBlank() ? null : v.trim(); }
}

package rw.afriteck.pms.web.staff;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** New staff member. Username and first password only exist at creation; roles are a separate card on edit. */
@Getter
@Setter
public class StaffForm {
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
    private LocalDate hireDate = LocalDate.now();

    @NotNull
    private UUID hotelBranchId;

    /** Without the hotel code; the service composes HOTELCODE-username. */
    @NotBlank
    @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9._-]{2,49}$")
    private String username;

    /** Left empty, a temporary password is generated and shown once. */
    private String password;

    private Set<UUID> roleIds = new HashSet<>();

    public void setFirstName(String v) { this.firstName = v == null ? null : v.trim(); }
    public void setLastName(String v) { this.lastName = v == null ? null : v.trim(); }
    public void setUsername(String v) { this.username = v == null ? null : v.trim(); }
    public void setEmail(String v) { this.email = v == null || v.isBlank() ? null : v.trim(); }
    public void setContactNumber(String v) { this.contactNumber = v == null || v.isBlank() ? null : v.trim(); }
    public void setPosition(String v) { this.position = v == null || v.isBlank() ? null : v.trim(); }
}

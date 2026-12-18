package rw.afriteck.pms.web.staff;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
public class RoleForm {
    /** Fixed after creation (the service has no rename). */
    @NotBlank @Size(max = 50)
    private String name;

    @Size(max = 255)
    private String description;

    private Set<String> permissionCodes = new HashSet<>();

    public void setName(String v) { this.name = v == null ? null : v.trim().toUpperCase(java.util.Locale.ROOT); }
    public void setDescription(String v) { this.description = v == null || v.isBlank() ? null : v.trim(); }
}

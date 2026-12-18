package rw.afriteck.pms.web.staff;

import lombok.Getter;
import lombok.Setter;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Getter
@Setter
public class StaffRolesForm {
    private Set<UUID> roleIds = new HashSet<>();
}

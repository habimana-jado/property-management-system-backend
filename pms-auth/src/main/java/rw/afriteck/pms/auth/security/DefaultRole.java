package rw.afriteck.pms.auth.security;

import java.util.Set;

public record DefaultRole(String name, String description, boolean systemDefined, Set<String> permissionCodes) {
    /** A null set means every permission in the catalog. */
    public boolean grantsEverything() { return permissionCodes == null; }
}

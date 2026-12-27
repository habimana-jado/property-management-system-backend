package rw.afriteck.pms.auth.dtos;

import java.util.UUID;

public record PlatformPrincipal(UUID operatorId, String username) implements java.security.Principal {
    /** The operator's login name, so audit trails can say who did something. */
    @Override
    public String getName() {
        return username;
    }
}

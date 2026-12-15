package rw.afriteck.pms.web.support;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import rw.afriteck.pms.auth.security.StaffPrincipal;

import java.util.Arrays;
import java.util.UUID;

/** Read-only view of the signed-in staff member for templates ({@code ${@uiUser.has('X')}}) and the nav. */
@Component("uiUser")
public class UiUser {

    public boolean signedIn() {
        return principal() != null;
    }

    /** Full login name, e.g. LKS-cashier1. */
    public String name() {
        StaffPrincipal p = principal();
        return p == null ? "" : p.username();
    }

    /** Display only: the hotel code is the part of the login name before the first dash. */
    public String hotelCode() {
        String n = name();
        int i = n.indexOf('-');
        return i > 0 ? n.substring(0, i) : "";
    }

    public UUID branchId() {
        StaffPrincipal p = principal();
        return p == null ? null : p.hotelBranchId();
    }

    public boolean has(String authority) {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a != null && a.getAuthorities().stream().anyMatch(g -> g.getAuthority().equals(authority));
    }

    public boolean hasAny(String... authorities) {
        return Arrays.stream(authorities).anyMatch(this::has);
    }

    private StaffPrincipal principal() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a != null && a.isAuthenticated() && a.getPrincipal() instanceof StaffPrincipal p ? p : null;
    }
}

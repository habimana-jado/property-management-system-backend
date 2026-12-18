package rw.afriteck.pms.auth.helpers;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import rw.afriteck.pms.common.exception.ForbiddenException;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * Nobody may hand out, or take away, privileges they do not hold themselves. Without this a user who may manage
 * staff or roles could give an ADMIN role to a new account and take over the hotel.
 */
public final class PrivilegeRules {
    private PrivilegeRules() {}

    /** Permission codes of the signed-in user (empty when nobody is signed in). */
    public static Set<String> currentAuthorities() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null) {
            return Set.of();
        }
        return a.getAuthorities().stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet());
    }

    /** The requester must hold every one of {@code permissions}. */
    public static void requireCanGrant(Set<String> requesterAuthorities, Set<String> permissions) {
        if (!requesterAuthorities.containsAll(permissions)) {
            throw new ForbiddenException("INSUFFICIENT_PRIVILEGE",
                    "You cannot give or change permissions that you do not have yourself");
        }
    }
}

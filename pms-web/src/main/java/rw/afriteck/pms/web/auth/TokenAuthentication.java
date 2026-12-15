package rw.afriteck.pms.web.auth;

import io.jsonwebtoken.Claims;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import rw.afriteck.pms.auth.security.JwtTokenProvider;
import rw.afriteck.pms.auth.security.StaffPrincipal;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Turns the access token issued by AuthService into the session Authentication.
 * Same mapping as the API's JwtAuthenticationFilter, so every @PreAuthorize permission string behaves identically.
 * The token itself is not kept: the session holds only the principal and its authorities.
 */
final class TokenAuthentication {

    private TokenAuthentication() {}

    static UsernamePasswordAuthenticationToken fromAccessToken(JwtTokenProvider tokens, String accessToken) {
        Claims c = tokens.parseClaims(accessToken);
        StaffPrincipal principal = new StaffPrincipal(
                UUID.fromString(c.getSubject()),
                uuid(c.get("staffId", String.class)),
                c.get("username", String.class),
                uuid(c.get("hotelId", String.class)),
                uuid(c.get("hotelBranchId", String.class)));

        boolean mustChange = Boolean.TRUE.equals(c.get("mustChangePassword", Boolean.class));
        List<GrantedAuthority> grants = mustChange
                ? List.of(new SimpleGrantedAuthority("PASSWORD_CHANGE_ONLY"))
                : authorities(c);
        return UsernamePasswordAuthenticationToken.authenticated(principal, null, grants);
    }

    private static List<GrantedAuthority> authorities(Claims c) {
        Collection<?> codes = c.get("authorities", Collection.class);
        return codes == null ? List.of()
                : codes.stream().map(String::valueOf).<GrantedAuthority>map(SimpleGrantedAuthority::new).toList();
    }

    private static UUID uuid(String s) {
        return s == null ? null : UUID.fromString(s);
    }
}

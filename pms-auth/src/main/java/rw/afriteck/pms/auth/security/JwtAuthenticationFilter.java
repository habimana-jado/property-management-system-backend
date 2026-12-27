package rw.afriteck.pms.auth.security;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import rw.afriteck.pms.auth.dtos.PlatformPrincipal;
import rw.afriteck.pms.common.tenant.TenantContext;

import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider tokenProvider;

    /** Optional: only present when the subscription module is part of the application. */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private rw.afriteck.pms.common.subscription.SubscriptionGate subscriptionGate;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            String header = request.getHeader(HttpHeaders.AUTHORIZATION);
            if (header != null && header.startsWith("Bearer ")) {
                String token = header.substring(7);
                if (tokenProvider.isValid(token)) {
                    Claims claims = tokenProvider.parseClaims(token);
                    String type = claims.get("type", String.class);

                    if ("access".equals(type)) {
                        StaffPrincipal principal = staffPrincipal(claims);
                        boolean mustChange = Boolean.TRUE.equals(claims.get("mustChangePassword", Boolean.class));
                        List<SimpleGrantedAuthority> grants = mustChange
                                ? List.of(new SimpleGrantedAuthority("PASSWORD_CHANGE_ONLY"))
                                : authorities(claims);
                        SecurityContextHolder.getContext().setAuthentication(
                                new UsernamePasswordAuthenticationToken(principal, null, grants));
                        if (principal.hotelId() != null) {
                            TenantContext.set(principal.hotelId());
                            if (blockedBySubscription(request, response, principal.hotelId())) {
                                return;
                            }
                        }
                    }else if ("platform-access".equals(type)) {
                        PlatformPrincipal principal = new PlatformPrincipal(
                                UUID.fromString(claims.getSubject()), claims.get("username", String.class));
                        boolean mustChange = Boolean.TRUE.equals(claims.get("mustChangePassword", Boolean.class));
                        List<SimpleGrantedAuthority> grants = mustChange
                                ? List.of(new SimpleGrantedAuthority("PASSWORD_CHANGE_ONLY"))
                                : authorities(claims);
                        SecurityContextHolder.getContext().setAuthentication(
                                new UsernamePasswordAuthenticationToken(principal, null, grants));
                        // deliberately no tenant: platform operators never act inside a hotel
                    }
                }
            }
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    /**
     * Applies the subscription's access level to an API call: cancelled = nothing, payment-only = just the subscription
     * and password endpoints, read-only = reads only (plus the same two groups). Answers 403 and tells the caller why.
     */
    private boolean blockedBySubscription(HttpServletRequest request, HttpServletResponse response, UUID hotelId) throws IOException {
        if (subscriptionGate == null) {
            return false;
        }
        var level = subscriptionGate.accessLevel(hotelId);
        String path = request.getRequestURI();
        boolean payOrPassword = path.startsWith("/api/v1/pms/subscription") || path.startsWith("/api/v1/pms/auth/");
        String method = request.getMethod();
        boolean read = "GET".equals(method) || "HEAD".equals(method) || "OPTIONS".equals(method);
        String code = switch (level) {
            case FULL -> null;
            case BLOCKED -> "SUBSCRIPTION_CLOSED";
            case PAYMENT_ONLY -> payOrPassword ? null : "SUBSCRIPTION_PAYMENT_REQUIRED";
            case READ_ONLY -> read || payOrPassword ? null : "SUBSCRIPTION_READ_ONLY";
        };
        if (code == null) {
            return false;
        }
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json");
        response.getWriter().write("{\"errorCode\":\"" + code + "\",\"message\":\"Your subscription does not allow this. Open the subscription page to renew.\",\"status\":403}");
        return true;
    }

    @SuppressWarnings("unchecked")
    private Authentication buildAuthentication(Claims claims) {
        UUID userId = UUID.fromString(claims.getSubject());

        String staffIdStr = claims.get("staffId", String.class);
        UUID staffId = staffIdStr != null ? UUID.fromString(staffIdStr) : null;

        Collection<String> permissionCodes = claims.get("authorities", Collection.class);
        List<SimpleGrantedAuthority> authorities = permissionCodes == null
                ? List.of()
                : permissionCodes.stream().map(SimpleGrantedAuthority::new).toList();

        String hotelBranchIdStr = claims.get("hotelBranchId", String.class);
        UUID hotelBranchId = hotelBranchIdStr != null ? UUID.fromString(hotelBranchIdStr) : null;
        String hotelIdStr = claims.get("hotelId", String.class);
        UUID hotelId = hotelIdStr != null ? UUID.fromString(hotelIdStr) : null;

        StaffPrincipal principal = new StaffPrincipal(userId, staffId,
                claims.get("username", String.class), hotelId, hotelBranchId);

        return new UsernamePasswordAuthenticationToken(principal, null, authorities);
    }

    private List<SimpleGrantedAuthority> authorities(Claims claims) {
        Collection<?> codes = claims.get("authorities", Collection.class);
        return codes == null ? List.of()
                : codes.stream().map(String::valueOf).map(SimpleGrantedAuthority::new).toList();
    }

    private StaffPrincipal staffPrincipal(Claims claims) {
        String staffId = claims.get("staffId", String.class);
        String hotelId = claims.get("hotelId", String.class);
        String branchId = claims.get("hotelBranchId", String.class);
        return new StaffPrincipal(
                UUID.fromString(claims.getSubject()),
                staffId != null ? UUID.fromString(staffId) : null,
                claims.get("username", String.class),
                hotelId != null ? UUID.fromString(hotelId) : null,
                branchId != null ? UUID.fromString(branchId) : null);
    }
}

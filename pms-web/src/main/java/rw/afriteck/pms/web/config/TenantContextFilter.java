package rw.afriteck.pms.web.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.common.tenant.TenantContext;

import java.io.IOException;

/**
 * Sets the tenant from the signed-in session, exactly as JwtAuthenticationFilter does for the API.
 * The hotel always comes from the session principal, never from a request parameter.
 * Deliberately NOT a Spring bean: it must only run inside the web chain.
 */
public class TenantContextFilter extends OncePerRequestFilter {

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().startsWith(request.getContextPath() + "/assets/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            Authentication a = SecurityContextHolder.getContext().getAuthentication();
            if (a != null && a.isAuthenticated() && a.getPrincipal() instanceof StaffPrincipal p && p.hotelId() != null) {
                TenantContext.set(p.hotelId());
            }
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }
}

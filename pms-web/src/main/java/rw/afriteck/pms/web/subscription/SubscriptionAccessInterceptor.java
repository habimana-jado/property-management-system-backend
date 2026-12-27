package rw.afriteck.pms.web.subscription;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import rw.afriteck.pms.auth.security.StaffPrincipal;
import rw.afriteck.pms.common.subscription.AccessLevel;
import rw.afriteck.pms.subscription.service.SubscriptionService;

import java.io.IOException;

/**
 * Applies the subscription to every page of the signed-in hotel:
 * read-only = pages can be looked at but nothing can be changed; payment-only = only the subscription page;
 * cancelled = signed out. The subscription page, password change and sign-out always work, so a hotel can always pay.
 * The same rule exists for the API (JwtAuthenticationFilter), so the browser cannot be bypassed with a token.
 */
@Component
@RequiredArgsConstructor
class SubscriptionAccessInterceptor implements HandlerInterceptor {

    private final SubscriptionService subscriptions;

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof StaffPrincipal me) || me.hotelId() == null) {
            return true;
        }
        AccessLevel level = subscriptions.snapshot(me.hotelId()).level();
        if (level == AccessLevel.FULL) {
            return true;
        }
        String path = req.getRequestURI().substring(req.getContextPath().length());
        if (path.matches(".*\\.[A-Za-z0-9]{2,5}$")) {
            return true;                                                    // scripts, styles, images, the manifest
        }
        if (level == AccessLevel.BLOCKED) {
            SecurityContextHolder.clearContext();
            HttpSession session = req.getSession(false);
            if (session != null) session.invalidate();
            return redirect(req, res, "/login?closed");
        }
        boolean alwaysAllowed = path.startsWith("/subscription") || path.startsWith("/password/") || path.equals("/logout");
        boolean read = "GET".equals(req.getMethod()) || "HEAD".equals(req.getMethod());
        if (alwaysAllowed || (level == AccessLevel.READ_ONLY && read)) {
            return true;
        }
        return redirect(req, res, "/subscription?locked=" + (level == AccessLevel.READ_ONLY ? "readonly" : "payment"));
    }

    /** A normal redirect, or the htmx equivalent when the request came from a button that swaps part of a page. */
    private static boolean redirect(HttpServletRequest req, HttpServletResponse res, String target) throws IOException {
        String url = req.getContextPath() + target;
        if ("true".equals(req.getHeader("HX-Request"))) {
            res.setHeader("HX-Redirect", url);
            res.setStatus(HttpServletResponse.SC_OK);
        } else {
            res.sendRedirect(url);
        }
        return false;
    }
}

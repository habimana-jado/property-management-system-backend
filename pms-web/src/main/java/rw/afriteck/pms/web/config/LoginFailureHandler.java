package rw.afriteck.pms.web.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;

import java.io.IOException;

/** Distinguishes "wrong credentials" from "account or hotel not allowed" without leaking which one a name is. */
class LoginFailureHandler implements AuthenticationFailureHandler {

    @Override
    public void onAuthenticationFailure(HttpServletRequest req, HttpServletResponse res, AuthenticationException ex)
            throws IOException {
        String reason = (ex instanceof DisabledException || ex instanceof LockedException) ? "blocked" : "credentials";
        res.sendRedirect(req.getContextPath() + "/login?error=" + reason);
    }
}

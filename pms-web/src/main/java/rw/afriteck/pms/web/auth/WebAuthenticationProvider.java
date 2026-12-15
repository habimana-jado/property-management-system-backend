package rw.afriteck.pms.web.auth;

import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import rw.afriteck.pms.auth.dtos.LoginRequest;
import rw.afriteck.pms.auth.dtos.LoginResponse;
import rw.afriteck.pms.auth.security.JwtTokenProvider;
import rw.afriteck.pms.auth.service.AuthService;
import rw.afriteck.pms.common.exception.BusinessException;
import rw.afriteck.pms.common.exception.ForbiddenException;

/**
 * Form login that reuses AuthService.login, so the browser and the API share one set of rules:
 * HOTELCODE-username names, credential check, active hotel, last-login stamp, mustChangePassword.
 * Not a Spring bean on purpose: it is wired into the web chain only (see WebSecurityConfig).
 */
public class WebAuthenticationProvider implements AuthenticationProvider {

    private final AuthService authService;
    private final JwtTokenProvider tokens;

    public WebAuthenticationProvider(AuthService authService, JwtTokenProvider tokens) {
        this.authService = authService;
        this.tokens = tokens;
    }

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        String username = String.valueOf(authentication.getPrincipal());
        String password = String.valueOf(authentication.getCredentials());
        LoginResponse response;
        try {
            response = authService.login(new LoginRequest(username, password));
        } catch (ForbiddenException e) {                 // suspended hotel, account without a hotel
            throw new DisabledException(e.getMessage(), e);
        } catch (BusinessException e) {
            throw new BadCredentialsException("Invalid credentials", e);
        }
        return TokenAuthentication.fromAccessToken(tokens, response.accessToken());
    }

    /** Used after a password change: same mapping, fresh authorities, restriction lifted. */
    public static Authentication refreshed(JwtTokenProvider tokens, LoginResponse response) {
        return TokenAuthentication.fromAccessToken(tokens, response.accessToken());
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}

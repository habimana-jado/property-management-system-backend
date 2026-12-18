package rw.afriteck.pms.web.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.util.matcher.MediaTypeRequestMatcher;
import rw.afriteck.pms.auth.security.JwtTokenProvider;
import rw.afriteck.pms.auth.service.AuthService;
import rw.afriteck.pms.web.auth.WebAuthenticationProvider;

import java.util.Set;

/**
 * Browser chain: session + form login + CSRF. It is the catch-all (order 2); the REST API keeps its own
 * stateless JWT chain, which must be restricted to /api/** (see the patch to pms-auth's SecurityConfig).
 */
@Slf4j
@Configuration
public class WebSecurityConfig {

    static final String PASSWORD_CHANGE_ONLY = "PASSWORD_CHANGE_ONLY";

    @Bean
    @Order(2)
    SecurityFilterChain webChain(HttpSecurity http, AuthService authService, JwtTokenProvider tokens) throws Exception {
        // A manager with NO parent: if the form provider rejects a login, nothing else may retry it
        // (the global manager would authenticate the raw typed name and skip the hotel-active check).
        var manager = new ProviderManager(new WebAuthenticationProvider(authService, tokens));
        var requestCache = new HttpSessionRequestCache();
        var htmlOnly = new MediaTypeRequestMatcher(MediaType.TEXT_HTML);
        htmlOnly.setIgnoredMediaTypes(Set.of(MediaType.ALL));   // ignore "Accept: */*" requests
        requestCache.setRequestMatcher(req -> "GET".equals(req.getMethod()) && htmlOnly.matches(req));

        return http
                .authenticationManager(manager)
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/login", "/error", "/assets/**", "/favicon.png",
                                "/manifest.json", "/service-worker.js", "/offline.html",
                                "/.well-known/**").permitAll()
                        .requestMatchers("/password/**").authenticated()
                        .anyRequest().access((auth, ctx)
                                -> new AuthorizationDecision(fullyAuthenticated(auth.get()))))
                .formLogin(f -> f.loginPage("/login").defaultSuccessUrl("/", false)
                        .failureHandler(new LoginFailureHandler()).permitAll())
                .requestCache(c -> c.requestCache(requestCache))
                .logout(l -> l.logoutUrl("/logout").logoutSuccessUrl("/login?logout")
                        .invalidateHttpSession(true).deleteCookies("JSESSIONID"))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(new HtmxAwareEntryPoint("/login"))
                        .accessDeniedHandler((req, res, ex) -> {
                            Authentication a = org.springframework.security.core.context.SecurityContextHolder
                                    .getContext().getAuthentication();
                            // CSRF and authorization failures happen in the filter chain, before any controller,
                            // so nothing else logs them: say what was refused and why.
                            log.warn("Access denied: {} {} by {} ({}: {})", req.getMethod(), req.getRequestURI(),
                                    a == null ? "anonymous" : a.getName(), ex.getClass().getSimpleName(), ex.getMessage());
                            if (a != null && a.getAuthorities().stream()
                                    .anyMatch(g -> PASSWORD_CHANGE_ONLY.equals(g.getAuthority()))) {
                                res.sendRedirect(req.getContextPath() + "/password/change");
                            } else {
                                res.sendError(403);
                            }
                        }))
                // after the session is loaded, before any controller or view opens a Hibernate session
                .addFilterBefore(new TenantContextFilter(), AuthorizationFilter.class)
                .build();                                   // CSRF stays enabled here
    }

    /** Signed in, and not restricted to the "change your password" page. */
    private static boolean fullyAuthenticated(Authentication a) {
        return a != null && a.isAuthenticated() && !(a instanceof AnonymousAuthenticationToken)
                && a.getAuthorities().stream().noneMatch(g -> PASSWORD_CHANGE_ONLY.equals(g.getAuthority()));
    }
}

package rw.afriteck.pms.web.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.util.UriComponentsBuilder;
import rw.afriteck.pms.web.support.Languages;

import java.util.Map;

/**
 * {@code ?lang=rw} on any page switches the language: the choice is stored in the language cookie and the browser is
 * sent back to the same page without that parameter (so the address bar stays clean and filters are kept).
 * An unknown code is ignored. The redirect only ever targets the path the request came to, so it cannot be abused to
 * send a user elsewhere.
 */
@Component
@RequiredArgsConstructor
class LanguageInterceptor implements HandlerInterceptor {

    static final String PARAM = "lang";

    private final LocaleResolver localeResolver;

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
        String code = req.getParameter(PARAM);
        if (code == null) {
            return true;
        }
        Languages.find(code).ifPresent(l -> localeResolver.setLocale(req, res, l.locale()));

        if (!"GET".equalsIgnoreCase(req.getMethod())) {
            return true;
        }
        UriComponentsBuilder target = UriComponentsBuilder.fromPath(req.getRequestURI());
        for (Map.Entry<String, String[]> e : req.getParameterMap().entrySet()) {
            if (!PARAM.equals(e.getKey())) {
                for (String v : e.getValue()) {
                    target.queryParam(e.getKey(), v);
                }
            }
        }
        res.sendRedirect(target.build().encode().toUriString());
        return false;
    }
}

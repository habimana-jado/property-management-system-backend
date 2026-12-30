package rw.afriteck.pms.web.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import rw.afriteck.pms.web.support.NavInterceptor;

@Configuration
@RequiredArgsConstructor
class WebMvcConfig implements WebMvcConfigurer {

    private final NavInterceptor navInterceptor;
    private final LanguageInterceptor languageInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
                res.addHeader("Vary", "HX-Request");     // fragment and full page share a URL
                return true;
            }
        });
        registry.addInterceptor(languageInterceptor)
                .excludePathPatterns("/assets/**", "/error", "/manifest.json", "/service-worker.js", "/offline.html");
        registry.addInterceptor(navInterceptor)
                .excludePathPatterns("/assets/**", "/error", "/login",
                        "/manifest.json", "/service-worker.js", "/offline.html");
    }
}

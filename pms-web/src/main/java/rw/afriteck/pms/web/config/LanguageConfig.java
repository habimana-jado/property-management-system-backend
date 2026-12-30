package rw.afriteck.pms.web.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.CookieLocaleResolver;
import rw.afriteck.pms.web.support.Languages;

import java.time.Duration;

/**
 * The user's language is kept in a cookie (not the HTTP session) so it survives navigation, logout and the next login:
 * the choice stays until the user picks another one. Bean name {@code localeResolver} is what Spring MVC looks for.
 */
@Configuration
class LanguageConfig {

    static final String COOKIE = "pms-lang";

    @Bean
    LocaleResolver localeResolver() {
        CookieLocaleResolver resolver = new CookieLocaleResolver(COOKIE);
        resolver.setDefaultLocale(Languages.DEFAULT.locale());
        resolver.setCookieMaxAge(Duration.ofDays(365));
        resolver.setCookiePath("/");
        resolver.setCookieHttpOnly(true);
        return resolver;
    }
}

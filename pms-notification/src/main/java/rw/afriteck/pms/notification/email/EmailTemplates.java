package rw.afriteck.pms.notification.email;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.notification.config.NotificationProperties;

import java.io.IOException;
import java.io.InputStream;
import java.time.Year;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * Turns a template code and a set of values into an email. Templates live in {@code mail/<language>/<code>.html}
 * and {@code .txt} (the plain-text alternative); the subject comes from {@code mail/<language>/subjects.properties}.
 * A language without a template falls back to English, so a new language (Kinyarwanda) can be added one folder at a time.
 * Values are escaped by the template engine, so a business name with markup in it cannot inject HTML.
 */
@Component
public class EmailTemplates {

    private static final String FALLBACK_LANGUAGE = "en";

    private final SpringTemplateEngine html = engine(TemplateMode.HTML, ".html");
    private final SpringTemplateEngine text = engine(TemplateMode.TEXT, ".txt");
    private final NotificationProperties props;
    private final String baseUrl;

    public EmailTemplates(NotificationProperties props, @Value("${pms.public-base-url:}") String baseUrl) {
        this.props = props;
        this.baseUrl = baseUrl == null ? "" : baseUrl.replaceAll("/+$", "");
    }

    private static SpringTemplateEngine engine(TemplateMode mode, String suffix) {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("mail/");
        resolver.setSuffix(suffix);
        resolver.setTemplateMode(mode);
        resolver.setCharacterEncoding("UTF-8");
        resolver.setCacheable(true);
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        return engine;
    }

    /** True when a template with this code exists (in the language, or in English). */
    public boolean exists(String code, String language) {
        return languageOf(code, language) != null;
    }

    public RenderedEmail render(String code, String language, Map<String, String> model) {
        String lang = languageOf(code, language);
        if (lang == null) {
            throw new BusinessRuleViolationException("UNKNOWN_EMAIL_TEMPLATE", "No email template named " + code);
        }
        Map<String, Object> variables = new HashMap<>(model);
        variables.put("product", props.getProductName());
        variables.put("supportEmail", props.getSupportAddress());
        variables.put("baseUrl", baseUrl);
        variables.put("year", Year.now().getValue());
        Context context = new Context(Locale.forLanguageTag(lang), variables);
        String template = lang + "/" + code;
        return new RenderedEmail(subject(code, lang, variables), html.process(template, context), text.process(template, context).strip());
    }

    private String subject(String code, String lang, Map<String, Object> variables) {
        Properties subjects = new Properties();
        try {
            // every module may ship its own mail/<language>/subjects*.properties; all of them are read
            for (org.springframework.core.io.Resource r : new org.springframework.core.io.support.PathMatchingResourcePatternResolver()
                    .getResources("classpath*:mail/" + lang + "/subjects*.properties")) {
                try (InputStream in = r.getInputStream()) {
                    subjects.load(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read the email subjects for " + lang, e);
        }
        String subject = subjects.getProperty(code, code);
        for (Map.Entry<String, Object> v : variables.entrySet()) {
            subject = subject.replace("${" + v.getKey() + "}", String.valueOf(v.getValue()));
        }
        return subject.replaceAll("[\\r\\n]+", " ").strip();                // never a line break in a header
    }

    /** The language whose template to use: the requested one if it has this template, else English, else none. */
    private String languageOf(String code, String language) {
        if (code == null || !code.matches("[a-z0-9-]{1,60}")) {
            return null;
        }
        for (String lang : new String[]{language == null ? FALLBACK_LANGUAGE : language, FALLBACK_LANGUAGE}) {
            if (lang.matches("[a-z]{2,3}")
                    && new ClassPathResource("mail/" + lang + "/" + code + ".html").exists()
                    && new ClassPathResource("mail/" + lang + "/" + code + ".txt").exists()) {
                return lang;
            }
        }
        return null;
    }
}

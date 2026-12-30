package rw.afriteck.pms.web.support;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * The languages of the screens. Names are written in their own language and never translated, so a user who cannot
 * read the current language can still find his. Add a language here and add its {@code *_xx.properties} bundles.
 */
@Component("languages")
public class Languages {

    public record Language(String code, String label) {
        public Locale locale() { return Locale.forLanguageTag(code); }
    }

    public static final Language ENGLISH = new Language("en", "English");
    public static final Language KINYARWANDA = new Language("rw", "Ikinyarwanda");
    public static final Language DEFAULT = ENGLISH;

    private static final List<Language> ALL = List.of(ENGLISH, KINYARWANDA);

    public List<Language> all() { return ALL; }

    /** The language for a code from a request (case-insensitive), or empty when it is not offered. */
    public static Optional<Language> find(String code) {
        if (code == null) return Optional.empty();
        return ALL.stream().filter(l -> l.code().equalsIgnoreCase(code.trim())).findFirst();
    }
}

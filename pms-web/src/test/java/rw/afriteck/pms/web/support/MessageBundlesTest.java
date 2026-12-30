package rw.afriteck.pms.web.support;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Keeps the Kinyarwanda bundles in step with the English ones, so a screen text added in English is never forgotten
 * in the other language and a translation never breaks the message format.
 */
class MessageBundlesTest {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\d\\}");
    private static final Pattern SINGLE_QUOTE = Pattern.compile("(?<!')'(?!')");

    private static Map<String, String> load(Resource r) throws Exception {
        Properties p = new Properties();
        try (var in = new InputStreamReader(r.getInputStream(), StandardCharsets.UTF_8)) {
            p.load(in);
        }
        Map<String, String> out = new TreeMap<>();
        p.forEach((k, v) -> out.put(k.toString(), v.toString()));
        return out;
    }

    private static List<String> bundles() throws Exception {
        List<String> names = new ArrayList<>();
        for (Resource r : new PathMatchingResourcePatternResolver().getResources("classpath*:i18n/*.properties")) {
            String f = r.getFilename();
            if (f != null && !f.endsWith("_rw.properties")) {
                names.add(f.substring(0, f.length() - ".properties".length()));
            }
        }
        return names;
    }

    private static Resource res(String name) {
        return new PathMatchingResourcePatternResolver().getResource("classpath:i18n/" + name + ".properties");
    }

    @Test
    void every_english_text_has_a_kinyarwanda_text() throws Exception {
        List<String> problems = new ArrayList<>();
        for (String b : bundles()) {
            Resource rw = res(b + "_rw");
            if (!rw.exists()) {
                problems.add(b + "_rw.properties is missing");
                continue;
            }
            Map<String, String> en = load(res(b));
            Map<String, String> rwm = load(rw);
            en.keySet().stream().filter(k -> !rwm.containsKey(k)).forEach(k -> problems.add(b + ": no Kinyarwanda text for " + k));
        }
        assertThat(problems).isEmpty();
    }

    @Test
    void translations_keep_the_placeholders_of_the_english_text() throws Exception {
        List<String> problems = new ArrayList<>();
        for (String b : bundles()) {
            Map<String, String> en = load(res(b));
            Map<String, String> rwm = load(res(b + "_rw"));
            rwm.forEach((k, v) -> {
                if (en.containsKey(k)) {
                    List<String> a = placeholders(en.get(k));
                    List<String> c = placeholders(v);
                    if (!a.equals(c)) problems.add(b + ": " + k + " has " + c + " but English has " + a);
                }
            });
        }
        assertThat(problems).isEmpty();
    }

    @Test
    void a_message_with_arguments_doubles_its_apostrophes() throws Exception {
        // MessageFormat treats a single apostrophe as a quote and would swallow the arguments after it
        List<String> problems = new ArrayList<>();
        for (String b : bundles()) {
            load(res(b + "_rw")).forEach((k, v) -> {
                if (PLACEHOLDER.matcher(v).find() && SINGLE_QUOTE.matcher(v).find()) problems.add(b + ": " + k);
            });
        }
        assertThat(problems).isEmpty();
    }

    private static List<String> placeholders(String text) {
        List<String> out = new ArrayList<>();
        Matcher m = PLACEHOLDER.matcher(text);
        while (m.find()) out.add(m.group());
        out.sort(String::compareTo);
        return out;
    }
}

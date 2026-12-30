package rw.afriteck.pms.web.support;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class LanguagesTest {

    @Test
    void only_offered_languages_are_accepted_whatever_their_case() {
        assertThat(Languages.find("rw")).contains(Languages.KINYARWANDA);
        assertThat(Languages.find(" EN ")).contains(Languages.ENGLISH);
        assertThat(Languages.find("fr")).isEmpty();
        assertThat(Languages.find(null)).isEmpty();
        assertThat(Languages.find("")).isEmpty();
    }

    @Test
    void english_is_the_default_and_kinyarwanda_has_its_own_locale() {
        assertThat(Languages.DEFAULT).isEqualTo(Languages.ENGLISH);
        assertThat(Languages.KINYARWANDA.locale()).isEqualTo(Locale.forLanguageTag("rw"));
        assertThat(Languages.KINYARWANDA.label()).isEqualTo("Ikinyarwanda");
    }
}

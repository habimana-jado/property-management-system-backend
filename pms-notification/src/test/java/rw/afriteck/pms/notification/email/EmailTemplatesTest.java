package rw.afriteck.pms.notification.email;

import org.junit.jupiter.api.Test;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.notification.config.NotificationProperties;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmailTemplatesTest {

    private EmailTemplates templates(String support) {
        NotificationProperties props = new NotificationProperties();
        props.setProductName("Hotel Suite");
        props.setSupportAddress(support);
        return new EmailTemplates(props, "https://app.example.com/");
    }

    @Test
    void rendersHtmlTextAndSubjectFromTheTemplate() {
        RenderedEmail mail = templates("help@example.com").render("test", "en", Map.of("recipient", "anna@example.com"));

        assertThat(mail.subject()).isEqualTo("Hotel Suite: email setup works");
        assertThat(mail.html()).contains("anna@example.com").contains("help@example.com");
        assertThat(mail.text()).contains("anna@example.com").contains("Hotel Suite").contains("help@example.com");
    }

    @Test
    void theSupportLineIsLeftOutWhenNoSupportAddressIsSet() {
        RenderedEmail mail = templates("").render("test", "en", Map.of("recipient", "anna@example.com"));

        assertThat(mail.html()).doesNotContain("Need help?");
        assertThat(mail.text()).doesNotContain("Need help?");
    }

    @Test
    void valuesAreEscapedSoMarkupInANameCannotInjectHtml() {
        RenderedEmail mail = templates("").render("test", "en", Map.of("recipient", "<script>alert(1)</script>"));

        assertThat(mail.html()).doesNotContain("<script>").contains("&lt;script&gt;");
    }

    @Test
    void aLanguageWithoutTemplatesFallsBackToEnglish() {
        assertThat(templates("").exists("test", "rw")).isTrue();
        assertThat(templates("").render("test", "rw", Map.of("recipient", "a@b.rw")).subject()).contains("email setup works");
    }

    @Test
    void anUnknownOrSuspiciousTemplateCodeIsRefused() {
        EmailTemplates t = templates("");

        assertThat(t.exists("nope", "en")).isFalse();
        assertThat(t.exists("../application", "en")).isFalse();
        assertThatThrownBy(() -> t.render("nope", "en", Map.of())).isInstanceOf(BusinessRuleViolationException.class);
    }
}

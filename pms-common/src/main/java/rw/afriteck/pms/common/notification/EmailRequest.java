package rw.afriteck.pms.common.notification;

import java.util.Map;
import java.util.UUID;

/**
 * An email to send, described by a template and the values to fill in, never by finished text.
 *
 * @param to           the recipient's address
 * @param templateCode which template to use (for example "test"); see the templates of the notification module
 * @param model        values for the template; they are escaped when rendered
 * @param locale       language code of the template ("en"); an unknown language falls back to English
 * @param hotelId      the hotel the message is about, or null for platform messages such as a sign-up verification
 */
public record EmailRequest(String to, String templateCode, Map<String, String> model, String locale, UUID hotelId) {

    public EmailRequest {
        model = model == null ? Map.of() : Map.copyOf(model);
        locale = locale == null || locale.isBlank() ? "en" : locale.trim().toLowerCase();
    }

    public static EmailRequest of(String to, String templateCode, Map<String, String> model) {
        return new EmailRequest(to, templateCode, model, null, null);
    }
}

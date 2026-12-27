package rw.afriteck.pms.notification.email;

/** A finished message: subject, HTML body and the plain-text alternative. */
public record RenderedEmail(String subject, String html, String text) {}

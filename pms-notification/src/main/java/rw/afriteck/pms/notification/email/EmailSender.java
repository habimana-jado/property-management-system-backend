package rw.afriteck.pms.notification.email;

/** Delivers a finished email. Throws if the message could not be handed to the mail server. */
public interface EmailSender {
    void send(String to, RenderedEmail email);
}

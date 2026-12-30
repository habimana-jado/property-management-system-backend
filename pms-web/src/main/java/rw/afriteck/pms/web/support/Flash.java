package rw.afriteck.pms.web.support;

import rw.afriteck.pms.common.exception.BusinessException;

/**
 * A one-off message after a redirect: a message key with arguments, or the text of a rule violation. A rule violation
 * also carries its error code, so the page can show the translation {@code error.<CODE>} when the language has one and
 * the service's own text otherwise.
 */
public record Flash(String type, String key, Object[] args, String text, String code) {
    public static Flash success(String key, Object... args) { return new Flash("success", key, args, null, null); }
    public static Flash error(String key, Object... args)   { return new Flash("danger", key, args, null, null); }
    public static Flash errorText(String text)              { return new Flash("danger", null, new Object[0], text, null); }

    /** The message of a failed operation; a rule violation keeps its code so it can be translated. */
    public static Flash of(Exception e) {
        String code = e instanceof BusinessException be ? be.getErrorCode() : null;
        return new Flash("danger", null, new Object[0], e.getMessage(), code);
    }
}

package rw.afriteck.pms.web.support;

/** A one-off message after a redirect: either a message key with arguments, or literal text (e.g. a rule message). */
public record Flash(String type, String key, Object[] args, String text) {
    public static Flash success(String key, Object... args) { return new Flash("success", key, args, null); }
    public static Flash error(String key, Object... args)   { return new Flash("danger", key, args, null); }
    public static Flash errorText(String text)              { return new Flash("danger", null, new Object[0], text); }
}

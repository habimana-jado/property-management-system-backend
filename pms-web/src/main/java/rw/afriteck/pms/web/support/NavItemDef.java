package rw.afriteck.pms.web.support;

import java.util.List;

/** A sidebar entry. Visible when the user holds ANY of the listed permission codes. */
public record NavItemDef(String key, String icon, String url, List<String> anyAuthority) {
    public static NavItemDef of(String key, String icon, String url, String... anyAuthority) {
        return new NavItemDef(key, icon, url, List.of(anyAuthority));
    }
}

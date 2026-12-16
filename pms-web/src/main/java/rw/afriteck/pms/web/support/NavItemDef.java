package rw.afriteck.pms.web.support;

import java.util.List;

/**
 * A sidebar entry. Visible when the user holds ANY of the listed permission codes.
 * {@code prefixes} are further paths that belong to this entry (e.g. detail pages), so the sidebar stays on the module.
 */
public record NavItemDef(String key, String icon, String url, List<String> anyAuthority, List<String> prefixes) {

    public static NavItemDef of(String key, String icon, String url, String... anyAuthority) {
        return new NavItemDef(key, icon, url, List.of(anyAuthority), List.of());
    }

    public NavItemDef withPrefixes(String... more) {
        return new NavItemDef(key, icon, url, anyAuthority, List.of(more));
    }
}

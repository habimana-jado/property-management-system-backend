package rw.afriteck.pms.web.pos;

import rw.afriteck.pms.pos.security.PosPermissions.Code;

/** SpEL strings for the POS screens; every individual action keeps its own permission. */
final class PosAccess {
    private PosAccess() {}

    /** The register page: anyone who runs a shift or sells. */
    static final String REGISTER = "hasAnyAuthority('" + Code.SESSION_VIEW + "','" + Code.SALE_CREATE + "')";

    /** One sale (selling screen or receipt): sellers and people who may only look. */
    static final String SALE_ANY = "hasAnyAuthority('" + Code.SALE_VIEW + "','" + Code.SALE_CREATE + "')";

    /** The setup lists: view or manage. */
    static final String CATALOG_ANY = "hasAnyAuthority('" + Code.CATALOG_VIEW + "','" + Code.CATALOG_MANAGE + "')";
    static final String TERMINAL_ANY = "hasAnyAuthority('" + Code.TERMINAL_VIEW + "','" + Code.TERMINAL_MANAGE + "')";
}

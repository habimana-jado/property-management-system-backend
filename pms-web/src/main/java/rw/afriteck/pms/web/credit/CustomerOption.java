package rw.afriteck.pms.web.credit;

import java.util.UUID;

/** One entry of the customer picker. Not usable = credit not allowed or nothing available (shown, but not selectable). */
public record CustomerOption(UUID id, String label, boolean usable) {}

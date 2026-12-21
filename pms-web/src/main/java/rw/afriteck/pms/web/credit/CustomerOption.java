package rw.afriteck.pms.web.credit;

import java.math.BigDecimal;
import java.util.UUID;

/** One entry of the customer picker. {@code available} is what the customer may still take on credit. */
public record CustomerOption(UUID id, String label, boolean usable, BigDecimal available) {}

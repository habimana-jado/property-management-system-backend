package rw.afriteck.pms.web.stock;

import java.math.BigDecimal;
import java.util.UUID;

/** A staged line shown again after a failed post, so the user does not retype it. */
public record StockLineRow(UUID itemId, String itemLabel, BigDecimal quantity, UUID unitId, String unitCode) {}

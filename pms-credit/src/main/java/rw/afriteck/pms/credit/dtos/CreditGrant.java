package rw.afriteck.pms.credit.dtos;

import java.math.BigDecimal;
import java.util.UUID;

/** Credit granted against one source (a restaurant bill, a POS sale) and the user who granted it (null if unknown). */
public record CreditGrant(UUID sourceId, UUID grantedByUserId, BigDecimal amount) {}

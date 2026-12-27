package rw.afriteck.pms.common.subscription;

import java.util.UUID;

/** Port to the subscription module: what may this hotel's people do right now? Without the module, everything. */
public interface SubscriptionGate {
    AccessLevel accessLevel(UUID hotelId);
}

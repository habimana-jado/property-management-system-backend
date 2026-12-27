package rw.afriteck.pms.common.subscription;

import java.util.UUID;

/** Port used when a hotel is created: it starts its free trial. */
public interface SubscriptionLifecycle {
    void startTrial(UUID hotelId);
}

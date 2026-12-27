package rw.afriteck.pms.subscription.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import rw.afriteck.pms.common.subscription.AccessLevel;
import rw.afriteck.pms.common.subscription.SubscriptionGate;

import java.util.UUID;

@Component
@RequiredArgsConstructor
class SubscriptionGateImpl implements SubscriptionGate {

    private final SubscriptionService service;

    @Override
    public AccessLevel accessLevel(UUID hotelId) {
        return service.snapshot(hotelId).level();
    }
}

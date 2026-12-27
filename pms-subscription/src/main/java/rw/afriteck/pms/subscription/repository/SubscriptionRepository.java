package rw.afriteck.pms.subscription.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import rw.afriteck.pms.subscription.model.Subscription;
import rw.afriteck.pms.subscription.model.SubscriptionStatus;

import java.util.Optional;
import java.util.UUID;

public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {
    Optional<Subscription> findByHotelId(UUID hotelId);
    Page<Subscription> findByStatus(SubscriptionStatus status, Pageable pageable);
}

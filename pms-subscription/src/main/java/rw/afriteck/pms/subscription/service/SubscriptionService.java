package rw.afriteck.pms.subscription.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import rw.afriteck.pms.common.subscription.SubscriptionLifecycle;
import rw.afriteck.pms.subscription.model.OperatorAudit;
import rw.afriteck.pms.subscription.model.SubscriptionStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface SubscriptionService extends SubscriptionLifecycle {

    /** The signed-in hotel's subscription. */
    SubscriptionView current();

    /** Cached state of a hotel for the banner and access checks (refreshed every few seconds). */
    SubscriptionSnapshot snapshot(UUID hotelId);

    // ---- platform operators (no hotel in context; every change is audited with the operator's name and a reason)
    Page<SubscriptionView> list(SubscriptionStatus status, Pageable pageable);

    SubscriptionView get(UUID hotelId);

    SubscriptionView extend(UUID hotelId, int months, String reason, String operator);

    SubscriptionView setComplimentary(UUID hotelId, boolean complimentary, String reason, String operator);

    List<PlanView> plans();

    PlanView updatePlan(String code, String name, BigDecimal monthlyPrice, Integer trialDays, Boolean active, String operator);

    List<OperatorAudit> auditOf(UUID hotelId);
}

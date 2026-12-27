package rw.afriteck.pms.subscription.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.exception.ResourceNotFoundException;
import rw.afriteck.pms.common.tenant.TenantContext;
import rw.afriteck.pms.common.time.BusinessCalendar;
import rw.afriteck.pms.subscription.config.SubscriptionProperties;
import rw.afriteck.pms.subscription.model.OperatorAudit;
import rw.afriteck.pms.subscription.model.Plan;
import rw.afriteck.pms.subscription.model.Subscription;
import rw.afriteck.pms.subscription.model.SubscriptionStatus;
import rw.afriteck.pms.subscription.repository.OperatorAuditRepository;
import rw.afriteck.pms.subscription.repository.PlanRepository;
import rw.afriteck.pms.subscription.repository.SubscriptionRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class SubscriptionServiceImpl implements SubscriptionService {

    /** How long a hotel's state is reused before it is read again; short, because pages ask on every request. */
    static final long CACHE_MILLIS = 30_000;

    private record Cached(SubscriptionSnapshot snapshot, long at) {}

    private final SubscriptionRepository subscriptions;
    private final PlanRepository plans;
    private final OperatorAuditRepository audit;
    private final SubscriptionProperties props;
    private final BusinessCalendar calendar;
    private final Map<UUID, Cached> cache = new ConcurrentHashMap<>();

    private LocalDate today() {
        return LocalDate.now(calendar.zone());
    }

    // ------------------------------------------------------------------ hotel side

    @Override
    @Transactional
    public void startTrial(UUID hotelId) {
        if (subscriptions.findByHotelId(hotelId).isPresent()) {
            return;                                                         // never starts twice
        }
        Plan plan = plans.findByCode(props.getDefaultPlan())
                .orElseThrow(() -> new IllegalStateException("The default subscription plan does not exist: " + props.getDefaultPlan()));
        Instant now = Instant.now();
        Subscription s = new Subscription();
        s.setHotelId(hotelId);
        s.setPlan(plan);
        s.setStatus(SubscriptionStatus.TRIAL);
        s.setPeriodEnd(today().plusDays(plan.getTrialDays()));
        s.setCreatedAt(now);
        s.setUpdatedAt(now);
        subscriptions.save(s);
    }

    @Override
    @Transactional(readOnly = true)
    public SubscriptionView current() {
        return view(find(TenantContext.require()));
    }

    @Override
    public SubscriptionSnapshot snapshot(UUID hotelId) {
        long now = System.currentTimeMillis();
        Cached c = cache.get(hotelId);
        if (c != null && now - c.at() < CACHE_MILLIS) {
            return c.snapshot();
        }
        SubscriptionSnapshot fresh = subscriptions.findByHotelId(hotelId).map(this::snapshotOf).orElseGet(SubscriptionSnapshot::unrestricted);
        cache.put(hotelId, new Cached(fresh, now));
        return fresh;
    }

    private SubscriptionSnapshot snapshotOf(Subscription s) {
        LocalDate today = today();
        SubscriptionStatus status = SubscriptionRules.statusOn(s, today, props.getGraceDays(), props.getReadOnlyDays());
        return new SubscriptionSnapshot(status, SubscriptionRules.levelOf(status), s.isComplimentary(), s.getPeriodEnd(),
                ChronoUnit.DAYS.between(today, s.getPeriodEnd()));
    }

    // ------------------------------------------------------------------ operators

    @Override
    @Transactional(readOnly = true)
    public Page<SubscriptionView> list(SubscriptionStatus status, Pageable pageable) {
        return (status == null ? subscriptions.findAll(pageable) : subscriptions.findByStatus(status, pageable)).map(this::view);
    }

    @Override
    @Transactional(readOnly = true)
    public SubscriptionView get(UUID hotelId) {
        return view(find(hotelId));
    }

    @Override
    @Transactional
    public SubscriptionView extend(UUID hotelId, int months, String reason, String operator) {
        if (months < 1 || months > 24) {
            throw new BusinessRuleViolationException("INVALID_MONTHS", "Extend by 1 to 24 months");
        }
        requireReason(reason);
        Subscription s = find(hotelId);
        if (s.getStatus() == SubscriptionStatus.CANCELLED) {
            throw new BusinessRuleViolationException("SUBSCRIPTION_CANCELLED", "A cancelled subscription cannot be extended");
        }
        LocalDate before = s.getPeriodEnd();
        s.setPeriodEnd(SubscriptionRules.extendedEnd(before, today(), months));
        s.setEverPaid(true);
        refreshStatus(s);
        record(operator, "SUBSCRIPTION_EXTEND", hotelId, months + " month(s), " + before + " -> " + s.getPeriodEnd() + ": " + reason);
        evict(hotelId);
        return view(s);
    }

    @Override
    @Transactional
    public SubscriptionView setComplimentary(UUID hotelId, boolean complimentary, String reason, String operator) {
        requireReason(reason);
        Subscription s = find(hotelId);
        s.setComplimentary(complimentary);
        refreshStatus(s);
        record(operator, complimentary ? "SUBSCRIPTION_COMPLIMENTARY_ON" : "SUBSCRIPTION_COMPLIMENTARY_OFF", hotelId, reason);
        evict(hotelId);
        return view(s);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlanView> plans() {
        return plans.findAll().stream().map(SubscriptionServiceImpl::planView).toList();
    }

    @Override
    @Transactional
    public PlanView updatePlan(String code, String name, BigDecimal monthlyPrice, Integer trialDays, Boolean active, String operator) {
        Plan p = plans.findByCode(code).orElseThrow(() -> new ResourceNotFoundException("Plan", code));
        if (name != null && !name.isBlank()) p.setName(name.trim());
        if (monthlyPrice != null) {
            if (monthlyPrice.signum() < 0) throw new BusinessRuleViolationException("INVALID_PRICE", "The price cannot be negative");
            p.setMonthlyPrice(monthlyPrice);
        }
        if (trialDays != null) {
            if (trialDays < 0 || trialDays > 90) throw new BusinessRuleViolationException("INVALID_TRIAL", "A trial lasts 0 to 90 days");
            p.setTrialDays(trialDays);
        }
        if (active != null) p.setActive(active);
        record(operator, "PLAN_UPDATE", null, code + ": price " + p.getMonthlyPrice() + ", trial " + p.getTrialDays() + " days");
        return planView(p);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OperatorAudit> auditOf(UUID hotelId) {
        return hotelId == null ? audit.findTop100ByOrderByCreatedAtDesc() : audit.findTop100ByHotelIdOrderByCreatedAtDesc(hotelId);
    }

    // ------------------------------------------------------------------ helpers

    /** Brings the stored status in line with the dates (the daily job and every change do this). */
    public void refreshStatus(Subscription s) {
        s.setStatus(SubscriptionRules.statusOn(s, today(), props.getGraceDays(), props.getReadOnlyDays()));
        s.setUpdatedAt(Instant.now());
    }

    public void evict(UUID hotelId) {
        cache.remove(hotelId);
    }

    private Subscription find(UUID hotelId) {
        return subscriptions.findByHotelId(hotelId).orElseThrow(() -> new ResourceNotFoundException("Subscription", hotelId));
    }

    private static void requireReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleViolationException("REASON_REQUIRED", "A reason is required");
        }
    }

    private void record(String operator, String action, UUID hotelId, String detail) {
        OperatorAudit a = new OperatorAudit();
        a.setOperatorName(operator == null || operator.isBlank() ? "unknown" : operator);
        a.setAction(action);
        a.setHotelId(hotelId);
        a.setDetail(detail == null ? null : detail.substring(0, Math.min(detail.length(), 500)));
        a.setCreatedAt(Instant.now());
        audit.save(a);
    }

    private SubscriptionView view(Subscription s) {
        LocalDate today = today();
        SubscriptionStatus status = SubscriptionRules.statusOn(s, today, props.getGraceDays(), props.getReadOnlyDays());
        LocalDate graceEnd = s.getPeriodEnd().plusDays(props.getGraceDays());
        Plan p = s.getPlan();
        return new SubscriptionView(s.getHotelId(), p.getCode(), p.getName(), p.getMonthlyPrice(), p.getCurrency(), status,
                SubscriptionRules.levelOf(status), s.isComplimentary(), s.isEverPaid(), s.getPeriodEnd(),
                ChronoUnit.DAYS.between(today, s.getPeriodEnd()), graceEnd, graceEnd.plusDays(props.getReadOnlyDays()));
    }

    private static PlanView planView(Plan p) {
        return new PlanView(p.getId(), p.getCode(), p.getName(), p.getMonthlyPrice(), p.getCurrency(), p.getTrialDays(), p.isActive());
    }
}

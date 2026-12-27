package rw.afriteck.pms.subscription.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rw.afriteck.pms.common.exception.BusinessRuleViolationException;
import rw.afriteck.pms.common.subscription.AccessLevel;
import rw.afriteck.pms.common.time.BusinessCalendar;
import rw.afriteck.pms.subscription.config.SubscriptionProperties;
import rw.afriteck.pms.subscription.model.OperatorAudit;
import rw.afriteck.pms.subscription.model.Plan;
import rw.afriteck.pms.subscription.model.Subscription;
import rw.afriteck.pms.subscription.model.SubscriptionStatus;
import rw.afriteck.pms.subscription.repository.OperatorAuditRepository;
import rw.afriteck.pms.subscription.repository.PlanRepository;
import rw.afriteck.pms.subscription.repository.SubscriptionRepository;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubscriptionServiceImplTest {

    @Mock SubscriptionRepository subscriptions;
    @Mock PlanRepository plans;
    @Mock OperatorAuditRepository audit;
    @Mock BusinessCalendar calendar;

    private final SubscriptionProperties props = new SubscriptionProperties();
    private SubscriptionServiceImpl service;
    private final UUID hotel = UUID.randomUUID();
    private Plan plan;

    @BeforeEach
    void setUp() {
        org.mockito.Mockito.lenient().when(calendar.zone()).thenReturn(ZoneOffset.UTC);
        service = new SubscriptionServiceImpl(subscriptions, plans, audit, props, calendar);
        plan = new Plan();
        plan.setCode("STANDARD");
        plan.setName("Standard");
        plan.setTrialDays(14);
    }

    private Subscription existing(LocalDate periodEnd, boolean everPaid) {
        Subscription s = new Subscription();
        s.setHotelId(hotel);
        s.setPlan(plan);
        s.setPeriodEnd(periodEnd);
        s.setEverPaid(everPaid);
        s.setStatus(SubscriptionStatus.TRIAL);
        return s;
    }

    @Test
    void aNewHotelStartsATrialOfThePlansLength() {
        when(subscriptions.findByHotelId(hotel)).thenReturn(Optional.empty());
        when(plans.findByCode("STANDARD")).thenReturn(Optional.of(plan));

        service.startTrial(hotel);

        ArgumentCaptor<Subscription> saved = ArgumentCaptor.forClass(Subscription.class);
        verify(subscriptions).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(SubscriptionStatus.TRIAL);
        assertThat(saved.getValue().getPeriodEnd()).isEqualTo(LocalDate.now(ZoneOffset.UTC).plusDays(14));
        assertThat(saved.getValue().isComplimentary()).isFalse();
    }

    @Test
    void aTrialIsNeverStartedTwice() {
        when(subscriptions.findByHotelId(hotel)).thenReturn(Optional.of(existing(LocalDate.now().plusDays(3), false)));

        service.startTrial(hotel);

        verify(subscriptions, never()).save(any());
    }

    @Test
    void anOperatorExtensionAddsMonthsMarksItPaidAndIsAudited() {
        LocalDate end = LocalDate.now(ZoneOffset.UTC).plusDays(5);
        Subscription s = existing(end, false);
        when(subscriptions.findByHotelId(hotel)).thenReturn(Optional.of(s));

        SubscriptionView v = service.extend(hotel, 2, "MoMo payment 12345", "operator1");

        assertThat(s.getPeriodEnd()).isEqualTo(end.plusMonths(2));
        assertThat(s.isEverPaid()).isTrue();
        assertThat(v.status()).isEqualTo(SubscriptionStatus.ACTIVE);
        ArgumentCaptor<OperatorAudit> a = ArgumentCaptor.forClass(OperatorAudit.class);
        verify(audit).save(a.capture());
        assertThat(a.getValue().getOperatorName()).isEqualTo("operator1");
        assertThat(a.getValue().getAction()).isEqualTo("SUBSCRIPTION_EXTEND");
        assertThat(a.getValue().getDetail()).contains("MoMo payment 12345");
    }

    @Test
    void anExtensionNeedsAReasonAndASaneNumberOfMonths() {
        assertThatThrownBy(() -> service.extend(hotel, 1, " ", "op")).isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> service.extend(hotel, 0, "x", "op")).isInstanceOf(BusinessRuleViolationException.class);
        assertThatThrownBy(() -> service.extend(hotel, 25, "x", "op")).isInstanceOf(BusinessRuleViolationException.class);
        verify(audit, never()).save(any());
    }

    @Test
    void aCancelledSubscriptionCannotBeExtended() {
        Subscription s = existing(LocalDate.now().plusDays(1), true);
        s.setStatus(SubscriptionStatus.CANCELLED);
        when(subscriptions.findByHotelId(hotel)).thenReturn(Optional.of(s));

        assertThatThrownBy(() -> service.extend(hotel, 1, "x", "op")).isInstanceOf(BusinessRuleViolationException.class);
    }

    @Test
    void makingAHotelComplimentaryUnlocksItAtOnceAndIsAudited() {
        Subscription s = existing(LocalDate.now(ZoneOffset.UTC).minusDays(60), true);   // long expired: suspended
        when(subscriptions.findByHotelId(hotel)).thenReturn(Optional.of(s));

        SubscriptionView v = service.setComplimentary(hotel, true, "partner hotel", "op");

        assertThat(v.complimentary()).isTrue();
        assertThat(v.accessLevel()).isEqualTo(AccessLevel.FULL);
        verify(audit).save(any(OperatorAudit.class));
    }

    @Test
    void theStateOfAHotelIsReadOnceThenReusedBriefly() {
        when(subscriptions.findByHotelId(hotel)).thenReturn(Optional.of(existing(LocalDate.now(ZoneOffset.UTC).plusDays(5), false)));

        service.snapshot(hotel);
        service.snapshot(hotel);

        verify(subscriptions, times(1)).findByHotelId(hotel);
    }

    @Test
    void aHotelWithoutASubscriptionIsNotRestricted() {
        when(subscriptions.findByHotelId(hotel)).thenReturn(Optional.empty());

        assertThat(service.snapshot(hotel).level()).isEqualTo(AccessLevel.FULL);
    }
}

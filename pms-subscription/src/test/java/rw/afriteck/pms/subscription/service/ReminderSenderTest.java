package rw.afriteck.pms.subscription.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import rw.afriteck.pms.common.notification.EmailRequest;
import rw.afriteck.pms.common.notification.NotificationService;
import rw.afriteck.pms.common.tenant.HotelDirectory;
import rw.afriteck.pms.subscription.config.SubscriptionProperties;
import rw.afriteck.pms.subscription.model.Plan;
import rw.afriteck.pms.subscription.model.Subscription;
import rw.afriteck.pms.subscription.model.SubscriptionStatus;
import rw.afriteck.pms.subscription.repository.ReminderLogRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReminderSenderTest {

    @Mock ReminderLogRepository reminders;
    @Mock ObjectProvider<NotificationService> notifications;
    @Mock ObjectProvider<HotelDirectory> hotels;
    @Mock NotificationService notificationService;
    @Mock HotelDirectory directory;

    private final UUID hotel = UUID.randomUUID();
    private ReminderSender sender;
    private Subscription sub;

    @BeforeEach
    void setUp() {
        sender = new ReminderSender(reminders, notifications, hotels, new SubscriptionProperties());
        Plan plan = new Plan();
        plan.setName("Standard");
        sub = new Subscription();
        sub.setId(UUID.randomUUID());
        sub.setHotelId(hotel);
        sub.setPlan(plan);
        sub.setPeriodEnd(LocalDate.parse("2027-03-10"));
    }

    private void mailPossible() {
        org.mockito.Mockito.lenient().when(notifications.getIfAvailable()).thenReturn(notificationService);
        org.mockito.Mockito.lenient().when(hotels.getIfAvailable()).thenReturn(directory);
        org.mockito.Mockito.lenient().when(directory.contactEmailOf(hotel)).thenReturn("owner@hotel.rw");
        org.mockito.Mockito.lenient().when(directory.hotelNameOf(hotel)).thenReturn("Lakeside");
    }

    @Test
    void remindersAreDueSevenThreeOneAndZeroDaysBeforeTheEnd() {
        for (long days : new long[]{7, 3, 1, 0}) {
            assertThat(ReminderSender.dueReminders(sub, SubscriptionStatus.TRIAL, days)).as("day " + days).hasSize(1);
        }
        assertThat(ReminderSender.dueReminders(sub, SubscriptionStatus.TRIAL, 5)).isEmpty();
        assertThat(ReminderSender.dueReminders(sub, SubscriptionStatus.ACTIVE, 14)).isEmpty();
    }

    @Test
    void eachStageAfterTheEndHasItsOwnMessage() {
        assertThat(ReminderSender.dueReminders(sub, SubscriptionStatus.PAST_DUE, -1)).extracting(ReminderSender.Due::template)
                .containsExactly("subscription-pastdue");
        assertThat(ReminderSender.dueReminders(sub, SubscriptionStatus.READ_ONLY, -5)).extracting(ReminderSender.Due::template)
                .containsExactly("subscription-readonly");
        assertThat(ReminderSender.dueReminders(sub, SubscriptionStatus.SUSPENDED, -30)).extracting(ReminderSender.Due::template)
                .containsExactly("subscription-suspended");
    }

    @Test
    void complimentaryAndCancelledSubscriptionsAreNeverReminded() {
        sub.setComplimentary(true);
        assertThat(ReminderSender.dueReminders(sub, SubscriptionStatus.ACTIVE, 1)).isEmpty();
        sub.setComplimentary(false);
        assertThat(ReminderSender.dueReminders(sub, SubscriptionStatus.CANCELLED, 1)).isEmpty();
    }

    @Test
    void aDueReminderIsQueuedOnceAndRemembered() {
        mailPossible();
        when(reminders.existsBySubscriptionIdAndReminderKey(sub.getId(), "END-3:2027-03-10")).thenReturn(false);

        sender.sendDue(sub, SubscriptionStatus.TRIAL, 3);

        ArgumentCaptor<EmailRequest> mail = ArgumentCaptor.forClass(EmailRequest.class);
        verify(notificationService).queueEmail(mail.capture());
        assertThat(mail.getValue().to()).isEqualTo("owner@hotel.rw");
        assertThat(mail.getValue().templateCode()).isEqualTo("subscription-reminder");
        assertThat(mail.getValue().model()).containsEntry("when", "in 3 days").containsEntry("hotelName", "Lakeside");
        verify(reminders).save(any());
    }

    @Test
    void aReminderAlreadySentIsNotSentAgain() {
        mailPossible();
        when(reminders.existsBySubscriptionIdAndReminderKey(sub.getId(), "END-1:2027-03-10")).thenReturn(true);

        sender.sendDue(sub, SubscriptionStatus.TRIAL, 1);

        verify(notificationService, never()).queueEmail(any());
    }

    @Test
    void withoutTheNotificationModuleNothingHappensAndNothingFails() {
        when(notifications.getIfAvailable()).thenReturn(null);
        when(hotels.getIfAvailable()).thenReturn(directory);

        sender.sendDue(sub, SubscriptionStatus.TRIAL, 3);

        verify(reminders, never()).save(any());
    }

    @Test
    void aFailureToQueueNeverBreaksTheDailyJob() {
        mailPossible();
        when(reminders.existsBySubscriptionIdAndReminderKey(any(), any())).thenReturn(false);
        when(notificationService.queueEmail(any())).thenThrow(new IllegalStateException("outbox down"));

        sender.sendDue(sub, SubscriptionStatus.TRIAL, 3);

        verify(reminders, never()).save(any());
    }
}

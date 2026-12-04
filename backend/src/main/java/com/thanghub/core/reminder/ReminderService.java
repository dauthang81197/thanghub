package com.thanghub.core.reminder;

import com.thanghub.core.common.UuidV7;
import com.thanghub.core.web.ApiProblem;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** The one place reminders are made, cancelled and delivered; other modules go through it (AD-5). */
@Service
public class ReminderService {
    static final Duration SNOOZE = Duration.ofMinutes(10);
    private static final Logger log = LoggerFactory.getLogger(ReminderService.class);

    private final ReminderRepository reminders;
    private final List<NotificationChannel> channels;
    private final Clock clock;

    private final ApplicationEventPublisher publisher;

    ReminderService(ReminderRepository reminders, List<NotificationChannel> channels,
            ApplicationEventPublisher publisher, Clock clock) {
        this.publisher = publisher;
        this.reminders = reminders;
        this.channels = channels;
        this.clock = clock;
    }

    /**
     * Plans a reminder at {@code dueAt}. A moment already past plans nothing.
     * The caller keeps {@code sourceType} within 40 characters and {@code title} within 300.
     */
    @Transactional
    public void schedule(String sourceType, UUID sourceId, String title, Instant eventAt, Instant dueAt) {
        Instant now = Instant.now(clock);
        if (dueAt.isBefore(now)) {
            return;
        }
        reminders.save(new Reminder(UuidV7.next(), sourceType, sourceId, title, eventAt, dueAt, now));
    }

    /** Nothing of this source shows from now on, snoozed ones included. What already shows stays. */
    @Transactional
    public void cancel(String sourceType, UUID sourceId) {
        reminders.deleteNeverShown(sourceType, sourceId);
        reminders.closeSnoozed(sourceType, sourceId, Instant.now(clock));
    }

    /**
     * Renames the source's reminders that have not shown yet, keeping their times.
     *
     * @return whether there was any
     */
    @Transactional
    public boolean retitle(String sourceType, UUID sourceId, String title) {
        return reminders.retitleNeverShown(sourceType, sourceId, title) > 0;
    }

    /**
     * Makes the scan wait until the caller's transaction ends. For a source about to lock its own row, which the
     * scan's listeners would otherwise find locked and pass over. Take it before locking that row.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void holdDelivery() {
        reminders.holdDelivery();
    }

    /** Shows everything that has come due. Safe to run twice or from two places at once. */
    @Transactional
    public int deliverDue() {
        reminders.joinDelivery();
        Instant now = Instant.now(clock);
        List<Reminder> due = reminders.lockDue(now);
        for (Reminder reminder : due) {
            channels.forEach(c -> c.deliver(reminder));
            boolean first = reminder.delivered(now);
            log.info("reminder {} delivered: due {}, sent {}", reminder.getId(), reminder.getDueAt(), now);
            if (first) {
                publisher.publishEvent(new ReminderFirstDelivered(
                        reminder.getSourceType(), reminder.getSourceId(), reminder.getEventAt()));
            }
        }
        return due.size();
    }

    List<Reminder> showing() {
        return reminders.findByDeliveredAtIsNotNullAndSeenAtIsNullOrderByDueAtDesc();
    }

    /** A reminder that is showing now, held until the transaction ends. */
    @Transactional
    Reminder showingOne(UUID id) {
        return requireShowing(id);
    }

    @Transactional
    void markSeen(UUID id) {
        requireShowing(id).seen(Instant.now(clock));
    }

    @Transactional
    void snooze(UUID id) {
        requireShowing(id).snooze(Instant.now(clock).plus(SNOOZE));
    }

    private Reminder requireShowing(UUID id) {
        return reminders.findForUpdate(id).filter(Reminder::isShowing)
                .orElseThrow(() -> ApiProblem.notFound("Nhắc này không còn hiện"));
    }
}

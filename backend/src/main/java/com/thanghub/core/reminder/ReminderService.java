package com.thanghub.core.reminder;

import com.thanghub.core.common.UuidV7;
import com.thanghub.core.web.ApiProblem;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The one place reminders are made, cancelled and delivered; other modules go through it (AD-5). */
@Service
public class ReminderService {
    static final Duration SNOOZE = Duration.ofMinutes(10);

    private final ReminderRepository reminders;
    private final List<NotificationChannel> channels;
    private final Clock clock;

    ReminderService(ReminderRepository reminders, List<NotificationChannel> channels, Clock clock) {
        this.reminders = reminders;
        this.channels = channels;
        this.clock = clock;
    }

    /** Plans a reminder at {@code dueAt}. A moment already past plans nothing. */
    @Transactional
    public void schedule(String sourceType, UUID sourceId, String title, Instant eventAt, Instant dueAt) {
        Instant now = Instant.now(clock);
        if (dueAt.isBefore(now)) {
            return;
        }
        reminders.save(new Reminder(UuidV7.next(), sourceType, sourceId, title, eventAt, dueAt, now));
    }

    /** Drops the source's reminders that never showed; ones the owner has seen on screen stay. */
    @Transactional
    public void cancel(String sourceType, UUID sourceId) {
        reminders.deleteNeverShown(sourceType, sourceId);
    }

    /** Shows everything that has come due. Safe to run twice or from two places at once. */
    @Transactional
    public int deliverDue() {
        Instant now = Instant.now(clock);
        List<Reminder> due = reminders.lockDue(now);
        for (Reminder reminder : due) {
            channels.forEach(c -> c.deliver(reminder));
            reminder.delivered(now);
        }
        return due.size();
    }

    List<Reminder> showing() {
        return reminders.findByDeliveredAtIsNotNullAndSeenAtIsNullOrderByDueAtDesc();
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
        return reminders.findById(id).filter(Reminder::isShowing)
                .orElseThrow(() -> ApiProblem.notFound("Nhắc này không còn hiện"));
    }
}

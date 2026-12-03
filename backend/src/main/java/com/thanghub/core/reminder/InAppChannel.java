package com.thanghub.core.reminder;

import org.springframework.stereotype.Component;

/** The app shows every delivered, unseen reminder, so delivering needs nothing beyond the record itself. */
@Component
class InAppChannel implements NotificationChannel {
    @Override
    public void deliver(Reminder reminder) {
        // nothing to send: GET /api/v1/reminders reads delivered reminders
    }
}

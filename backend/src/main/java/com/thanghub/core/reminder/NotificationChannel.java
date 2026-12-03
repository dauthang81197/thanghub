package com.thanghub.core.reminder;

/** A way of reaching the owner (AD-5). Only "in app" exists; email would be another implementation. */
public interface NotificationChannel {
    void deliver(Reminder reminder);
}

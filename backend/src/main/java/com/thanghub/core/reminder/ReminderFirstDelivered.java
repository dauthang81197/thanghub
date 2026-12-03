package com.thanghub.core.reminder;

import java.time.Instant;
import java.util.UUID;

/**
 * Published inside the scan's transaction when a reminder shows for the first time (not after a snooze),
 * so the module that made it can plan a following one.
 */
public record ReminderFirstDelivered(String sourceType, UUID sourceId, Instant eventAt) {}

package com.thanghub.english;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Spreads lessons over review sessions of at most {@link #MAX} lessons. Pure, so it is easy to test. */
final class SessionPlanner {
    static final int MAX = 5;

    /** {@code add} more lessons go to the session on {@code day}. */
    record Slot(LocalDate day, int add) {}

    private SessionPlanner() {}

    /**
     * First fills sessions on or after {@code start} that still have room, then puts the rest into
     * {@code ceil(rest / MAX)} new sessions of near-equal size on the nearest days without a session.
     */
    static List<Slot> plan(LocalDate start, Map<LocalDate, Integer> existing, int lessons) {
        List<Slot> slots = new ArrayList<>();
        int left = lessons;
        Map<LocalDate, Integer> sorted = new TreeMap<>(existing);
        for (var e : sorted.entrySet()) {
            if (left == 0) {
                break;
            }
            int room = MAX - e.getValue();
            if (!e.getKey().isBefore(start) && room > 0) {
                int take = Math.min(room, left);
                slots.add(new Slot(e.getKey(), take));
                left -= take;
            }
        }
        if (left > 0) {
            int sessions = (left + MAX - 1) / MAX;
            int base = left / sessions;
            int extra = left % sessions;
            LocalDate day = start;
            for (int i = 0; i < sessions; i++) {
                while (sorted.containsKey(day)) {
                    day = day.plusDays(1);
                }
                slots.add(new Slot(day, base + (i < extra ? 1 : 0)));
                day = day.plusDays(1);
            }
        }
        return slots;
    }
}

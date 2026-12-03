package com.thanghub.calendar;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** When a series happens. Counted in Vietnam local time, and always from the first date. */
final class Recurrence {
    static final String NONE = "none";
    static final Set<String> KINDS = Set.of(NONE, "daily", "weekly", "monthly");

    private Recurrence() {}

    /** The first occurrence at or after {@code from}; empty only for a one-off already before it. */
    static Optional<Instant> firstFrom(Instant start, String kind, Instant from) {
        if (!start.isBefore(from)) {
            return Optional.of(start);
        }
        if (NONE.equals(kind)) {
            return Optional.empty();
        }
        ZonedDateTime first = start.atZone(CalendarService.LOCAL_ZONE);
        long n = index(first, kind, from);
        Instant at = nth(first, kind, n);
        while (at.isBefore(from)) {
            at = nth(first, kind, ++n);
        }
        return Optional.of(at);
    }

    /** Every occurrence in {@code [from, to)}, soonest first. */
    static List<Instant> between(Instant start, String kind, Instant from, Instant to) {
        List<Instant> found = new ArrayList<>();
        Optional<Instant> next = firstFrom(start, kind, from);
        while (next.isPresent() && next.get().isBefore(to)) {
            found.add(next.get());
            next = firstFrom(start, kind, next.get().plusSeconds(1));
        }
        return found;
    }

    /** An index at or just before the one wanted, so an old series is not walked from its beginning. */
    private static long index(ZonedDateTime first, String kind, Instant from) {
        ZonedDateTime target = from.atZone(CalendarService.LOCAL_ZONE);
        return Math.max(0, unit(kind).between(first, target) - 1);
    }

    /** Counted from the first date, so "monthly on the 31st" returns to the 31st after a short month. */
    private static Instant nth(ZonedDateTime first, String kind, long n) {
        return first.plus(n, unit(kind)).toInstant();
    }

    private static ChronoUnit unit(String kind) {
        return switch (kind) {
            case "daily" -> ChronoUnit.DAYS;
            case "weekly" -> ChronoUnit.WEEKS;
            case "monthly" -> ChronoUnit.MONTHS;
            default -> throw new IllegalStateException("unknown repeat " + kind);
        };
    }
}

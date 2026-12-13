package com.thanghub.core.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class RolloverTest {
    private final LocalDate monday = LocalDate.of(2026, 12, 7);

    @Test
    void movesInStepsOfTwoDaysUntilTheDayIsNotPast() {
        assertThat(Rollover.next(monday, monday)).isEqualTo(monday);
        assertThat(Rollover.next(monday, monday.minusDays(3))).isEqualTo(monday);
        assertThat(Rollover.next(monday, monday.plusDays(1))).isEqualTo(monday.plusDays(2));
        assertThat(Rollover.next(monday, monday.plusDays(2))).isEqualTo(monday.plusDays(2));
        assertThat(Rollover.next(monday, monday.plusDays(7))).isEqualTo(monday.plusDays(8));
    }
}

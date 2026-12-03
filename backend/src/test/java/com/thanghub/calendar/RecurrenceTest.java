package com.thanghub.calendar;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class RecurrenceTest {

    private static Instant vn(String local) {
        return Instant.parse(local + ":00+07:00");
    }

    @Test
    void usesTheLastDayOfAShortMonthAndReturnsToTheThirtyFirst() {
        assertThat(Recurrence.between(vn("2027-01-31T09:00"), "monthly", vn("2027-02-01T00:00"), vn("2027-06-01T00:00")))
                .containsExactly(vn("2027-02-28T09:00"), vn("2027-03-31T09:00"), vn("2027-04-30T09:00"),
                        vn("2027-05-31T09:00"));
    }

    @Test
    void countsMonthsByTheVietnamDate() {
        // 03:00 on the 1st in Vietnam is still the previous month in UTC
        assertThat(Recurrence.firstFrom(vn("2027-01-01T03:00"), "monthly", vn("2027-01-02T00:00")))
                .contains(vn("2027-02-01T03:00"));
    }

    @Test
    void includesATimeExactlyAtTheStartOfTheRange() {
        assertThat(Recurrence.firstFrom(vn("2026-12-01T09:00"), "weekly", vn("2026-12-15T09:00")))
                .contains(vn("2026-12-15T09:00"));
    }

    @Test
    void aOneOffAlreadyPastHasNothingAhead() {
        assertThat(Recurrence.between(vn("2026-12-01T09:00"), "none", vn("2026-12-02T00:00"), vn("2027-01-01T00:00")))
                .isEqualTo(List.of());
    }
}

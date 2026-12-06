package com.thanghub.english;

import static org.assertj.core.api.Assertions.assertThat;

import com.thanghub.english.SessionPlanner.Slot;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SessionPlannerTest {
    private static final LocalDate D1 = LocalDate.of(2026, 12, 10);

    @Test
    void lessThanSixGoToOneSession() {
        assertThat(SessionPlanner.plan(D1, Map.of(), 3)).containsExactly(new Slot(D1, 3));
        assertThat(SessionPlanner.plan(D1, Map.of(), 5)).containsExactly(new Slot(D1, 5));
    }

    @Test
    void sixAreSplitThreeAndThreeAndTwelveFourEach() {
        assertThat(SessionPlanner.plan(D1, Map.of(), 6)).containsExactly(new Slot(D1, 3), new Slot(D1.plusDays(1), 3));
        assertThat(SessionPlanner.plan(D1, Map.of(), 12)).containsExactly(
                new Slot(D1, 4), new Slot(D1.plusDays(1), 4), new Slot(D1.plusDays(2), 4));
    }

    @Test
    void roomInAnExistingSessionIsUsedFirstAndTheRestSkipsDaysThatHaveASession() {
        assertThat(SessionPlanner.plan(D1, Map.of(D1, 3, D1.plusDays(1), 5), 4))
                .containsExactly(new Slot(D1, 2), new Slot(D1.plusDays(2), 2));
    }

    @Test
    void sessionsBeforeTheStartAreIgnoredAndNothingToPlaceGivesNothing() {
        assertThat(SessionPlanner.plan(D1, Map.of(D1.minusDays(1), 1), 1)).containsExactly(new Slot(D1, 1));
        assertThat(SessionPlanner.plan(D1, Map.of(), 0)).isEmpty();
    }
}

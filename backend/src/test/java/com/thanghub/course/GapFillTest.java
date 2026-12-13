package com.thanghub.course;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.ErrorResponseException;

class GapFillTest {

    @Test
    void splitsTheTextIntoPiecesAndNumberedBlanks() {
        GapFill g = GapFill.parse("take [[photos|pictures]] and [[forgot]].");
        assertThat(g.blanks()).isEqualTo(2);
        assertThat(g.parts()).containsExactly(
                new GapFill.Part("take ", null), new GapFill.Part(null, 1), new GapFill.Part(" and ", null),
                new GapFill.Part(null, 2), new GapFill.Part(".", null));
    }

    @Test
    void noTextMeansNoBlanks() {
        assertThat(GapFill.parse(null).blanks()).isZero();
        assertThat(GapFill.parse("Just a story.").blanks()).isZero();
    }

    @Test
    void marksEveryBlankRightIgnoringCaseAndSpaces() {
        GapFill g = GapFill.parse("[[blue pen]] in [[my bag]] on the [[table]]");
        GapFill.Marked m = g.mark(List.of("  Blue   PEN ", "my bag", "TABLE"));
        assertThat(m.score()).isEqualTo(3);
        assertThat(m.total()).isEqualTo(3);
        assertThat(m.results()).allMatch(GapFill.Result::correct);
    }

    @Test
    void acceptsAnyOfTheAnswers() {
        GapFill.Marked m = GapFill.parse("take [[photos|pictures]]").mark(List.of("pictures"));
        assertThat(m.score()).isEqualTo(1);
        assertThat(m.results().getFirst().answers()).containsExactly("photos", "pictures");
    }

    @Test
    void anEmptyOrMissingAnswerIsWrong() {
        GapFill g = GapFill.parse("[[a]] [[b]] [[c]]");
        GapFill.Marked m = g.mark(Arrays.asList("a", "", null));
        assertThat(m.score()).isEqualTo(1);
        assertThat(m.results().get(1).correct()).isFalse();
        assertThat(m.results().get(2).correct()).isFalse();
    }

    @Test
    void refusesAnswersThatDoNotMatchTheBlanks() {
        GapFill g = GapFill.parse("[[a]] [[b]] [[c]]");
        assertThatThrownBy(() -> g.mark(List.of("a", "b"))).isInstanceOf(ErrorResponseException.class)
                .satisfies(e -> assertThat(field(e)).isEqualTo("answers"));
    }

    @Test
    void refusesBrokenMarks() {
        for (String broken : List.of("x [[]] y", "x [[ | ]] y", "x [[open", "close]] x", "[[a [[b]]")) {
            assertThatThrownBy(() -> GapFill.parse(broken)).as(broken).isInstanceOf(ErrorResponseException.class)
                    .satisfies(e -> assertThat(field(e)).isEqualTo("exercise"));
        }
    }

    private static Object field(Throwable e) {
        var props = ((ErrorResponseException) e).getBody().getProperties();
        return props == null ? null : props.get("field");
    }
}

package com.thanghub.course;

import com.thanghub.core.web.ApiProblem;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * A fill-in-the-blanks exercise as the owner types it: text with each blank written {@code [[answer]]}, more than one
 * accepted answer split by {@code |}. The learner sees the text with numbered blanks; the answers stay on the server.
 */
final class GapFill {
    /** A piece of the text, or blank number {@code blank} (from 1) when {@code text} is null. */
    record Part(String text, Integer blank) {}

    record Result(int blank, String given, boolean correct, List<String> answers) {}

    record Marked(int score, int total, List<Result> results) {}

    private final List<Part> parts;
    private final List<List<String>> answers;

    private GapFill(List<Part> parts, List<List<String>> answers) {
        this.parts = parts;
        this.answers = answers;
    }

    /** An exercise with no text has no blanks. A broken mark is reported on {@code exercise}. */
    static GapFill parse(String source) {
        List<Part> parts = new ArrayList<>();
        List<List<String>> answers = new ArrayList<>();
        String text = source == null ? "" : source;
        int at = 0;
        while (at < text.length()) {
            int open = text.indexOf("[[", at);
            int stray = text.indexOf("]]", at);
            if (stray >= 0 && (open < 0 || stray < open)) {
                throw broken("Có \"]]\" mà không có \"[[\" mở trước");
            }
            if (open < 0) {
                parts.add(new Part(text.substring(at), null));
                break;
            }
            int close = text.indexOf("]]", open + 2);
            if (close < 0) {
                throw broken("Có \"[[\" chưa đóng bằng \"]]\"");
            }
            String inside = text.substring(open + 2, close);
            if (inside.contains("[[")) {
                throw broken("Có \"[[\" chưa đóng bằng \"]]\"");
            }
            List<String> accepted = Arrays.stream(inside.split("\\|")).map(String::strip).filter(s -> !s.isEmpty())
                    .toList();
            if (accepted.isEmpty()) {
                throw broken("Chỗ trống số " + (answers.size() + 1) + " chưa có đáp án");
            }
            if (open > at) {
                parts.add(new Part(text.substring(at, open), null));
            }
            answers.add(accepted);
            parts.add(new Part(null, answers.size()));
            at = close + 2;
        }
        return new GapFill(List.copyOf(parts), List.copyOf(answers));
    }

    List<Part> parts() {
        return parts;
    }

    int blanks() {
        return answers.size();
    }

    /** One answer per blank, in order; an empty one is wrong. */
    Marked mark(List<String> given) {
        if (given == null || given.size() != answers.size()) {
            throw ApiProblem.badRequest("answers", "Cần đúng " + answers.size() + " câu trả lời");
        }
        List<Result> results = new ArrayList<>();
        int score = 0;
        for (int i = 0; i < answers.size(); i++) {
            String said = given.get(i) == null ? "" : given.get(i);
            String wanted = normal(said);
            boolean correct = !wanted.isEmpty() && answers.get(i).stream().anyMatch(a -> normal(a).equals(wanted));
            if (correct) {
                score++;
            }
            results.add(new Result(i + 1, said, correct, answers.get(i)));
        }
        return new Marked(score, answers.size(), List.copyOf(results));
    }

    private static String normal(String s) {
        return s.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private static RuntimeException broken(String detail) {
        return ApiProblem.badRequest("exercise", detail);
    }
}

package com.thanghub.course;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.thanghub.core.common.UuidV7;
import com.thanghub.core.web.ApiProblem;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.ErrorResponseException;

/** Courses, their lessons in order, and the hand-ins of the exercises. Files are {@link CourseFileService}'s. */
@Service
class CourseService {
    private static final int MAX_TITLE = 200;
    private static final int MAX_LEVEL = 60;
    private static final int MAX_DESCRIPTION = 2000;
    private static final int MAX_EXERCISE_TITLE = 300;
    private static final int MAX_EXERCISE = 20000;

    record CourseDraft(String title, String level, String description) {}

    record LessonDraft(String title, String exerciseTitle, String exerciseText) {}

    record Stats(int bestScore, int total, long attempts, int cups) {}

    /** A course's cups and how many of its exercise lessons are done; lessons without blanks cannot earn a cup. */
    record Progress(int cups, int done, int graded) {
        static final Progress NONE = new Progress(0, 0, 0);
    }

    /** What a hand-in earned, and what the lesson holds now (cups never go down). */
    record Submitted(GapFill.Marked marked, int cups, int bestCups, boolean improved) {}

    /** The file keys a removal leaves behind, for the caller to discard once it is committed. */
    record Removed(List<String> keys) {}

    private final CourseRepository courses;
    private final CourseLessonRepository lessons;
    private final CourseAttemptRepository attempts;
    private final ObjectMapper json;
    private final Clock clock;

    CourseService(CourseRepository courses, CourseLessonRepository lessons, CourseAttemptRepository attempts,
            ObjectMapper json, Clock clock) {
        this.courses = courses;
        this.lessons = lessons;
        this.attempts = attempts;
        this.json = json;
        this.clock = clock;
    }

    // Courses

    List<Course> list() {
        return courses.findAllByOrderByCreatedAtAsc();
    }

    Map<UUID, Long> lessonCounts() {
        return lessons.countByCourse().stream()
                .collect(Collectors.toMap(CourseLessonRepository.Count::courseId, CourseLessonRepository.Count::lessons));
    }

    Course create(CourseDraft draft) {
        CourseDraft d = parse(draft);
        return courses.save(new Course(UuidV7.next(), d.title(), d.level(), d.description(), Instant.now(clock)));
    }

    @Transactional
    Course update(UUID id, CourseDraft draft) {
        Course course = lockCourse(id);
        CourseDraft d = parse(draft);
        course.update(d.title(), d.level(), d.description());
        return courses.save(course);
    }

    Course require(UUID id) {
        return courses.findById(id).orElseThrow(CourseService::courseGone);
    }

    /** Points the course at a cover already stored; returns the key of the one it had, or null. */
    @Transactional
    String replaceCover(UUID id, String key) {
        Course course = lockCourse(id);
        String old = course.getCoverKey();
        course.cover(key);
        return old;
    }

    @Transactional
    Removed deleteCourse(UUID id) {
        Course course = lockCourse(id);
        List<String> keys = new ArrayList<>();
        if (course.getCoverKey() != null) {
            keys.add(course.getCoverKey());
        }
        for (CourseLesson lesson : lessons.findByCourseIdOrderByPositionAscCreatedAtAsc(id)) {
            if (lesson.getVideoKey() != null) {
                keys.add(lesson.getVideoKey());
            }
        }
        courses.delete(course);
        return new Removed(keys);
    }

    // Lessons

    List<CourseLesson> lessonsOf(UUID courseId) {
        require(courseId);
        return lessons.findByCourseIdOrderByPositionAscCreatedAtAsc(courseId);
    }

    Map<UUID, Stats> statsOf(List<CourseLesson> of) {
        if (of.isEmpty()) {
            return Map.of();
        }
        // The best hand-in keeps its own total: an exercise edited since then may have a different number of blanks.
        Map<UUID, List<CourseAttempt>> byLesson = attempts.findByLessonIdIn(of.stream().map(CourseLesson::getId).toList())
                .stream().collect(Collectors.groupingBy(CourseAttempt::getLessonId));
        Map<UUID, Stats> stats = new java.util.HashMap<>();
        byLesson.forEach((lessonId, list) -> {
            CourseAttempt best = list.stream()
                    .max(java.util.Comparator.comparingDouble((CourseAttempt a) -> (double) a.getScore() / a.getTotal())
                            .thenComparingInt(CourseAttempt::getScore))
                    .orElseThrow();
            stats.put(lessonId, new Stats(best.getScore(), best.getTotal(), list.size(), cups(best.getScore(), best.getTotal())));
        });
        return stats;
    }

    /** 1 cup from half right, 2 from four fifths, 3 for all of it. */
    static int cups(int score, int total) {
        if (total <= 0) {
            return 0;
        }
        if (score >= total) {
            return 3;
        }
        if (score * 100 >= total * 80) {
            return 2;
        }
        return score * 100 >= total * 50 ? 1 : 0;
    }

    /** Cups and finished lessons of every course, by course id. */
    Map<UUID, Progress> progress() {
        List<CourseLesson> all = lessons.findAll();
        Map<UUID, Stats> stats = statsOf(all);
        Map<UUID, int[]> sums = new java.util.HashMap<>();
        for (CourseLesson lesson : all) {
            if (GapFill.parse(lesson.getExerciseText()).blanks() == 0) {
                continue;
            }
            Stats s = stats.get(lesson.getId());
            int[] sum = sums.computeIfAbsent(lesson.getCourseId(), k -> new int[3]);
            sum[0] += s == null ? 0 : s.cups();
            sum[1] += s != null && s.cups() > 0 ? 1 : 0;
            sum[2]++;
        }
        Map<UUID, Progress> result = new java.util.HashMap<>();
        sums.forEach((id, sum) -> result.put(id, new Progress(sum[0], sum[1], sum[2])));
        return result;
    }

    /** A new lesson goes last. Courses are locked so two additions never share a position. */
    @Transactional
    CourseLesson addLesson(UUID courseId, LessonDraft draft) {
        lockCourse(courseId);
        LessonDraft d = parse(draft);
        int position = lessons.lastPosition(courseId) + 1;
        return lessons.save(new CourseLesson(UuidV7.next(), courseId, position, d.title(), d.exerciseTitle(),
                d.exerciseText(), Instant.now(clock)));
    }

    @Transactional
    CourseLesson updateLesson(UUID id, LessonDraft draft) {
        CourseLesson lesson = lockLesson(id);
        LessonDraft d = parse(draft);
        lesson.update(d.title(), d.exerciseTitle(), d.exerciseText());
        return lessons.save(lesson);
    }

    CourseLesson requireLesson(UUID id) {
        return lessons.findById(id).orElseThrow(CourseService::lessonGone);
    }

    /** Points the lesson at a video already stored; returns the key of the one it had, or null. */
    @Transactional
    String replaceVideo(UUID id, String key, String name, long size) {
        CourseLesson lesson = lockLesson(id);
        String old = lesson.getVideoKey();
        lesson.video(key, name, size);
        return old;
    }

    /** The others close the gap, so the numbers stay 1, 2, 3. */
    @Transactional
    Removed deleteLesson(UUID id) {
        CourseLesson found = requireLesson(id);
        lockCourse(found.getCourseId());
        CourseLesson lesson = lockLesson(id);
        lessons.delete(lesson);
        lessons.flush();
        int position = 1;
        for (CourseLesson rest : lessons.findByCourseIdOrderByPositionAscCreatedAtAsc(lesson.getCourseId())) {
            rest.move(position++);
        }
        return new Removed(lesson.getVideoKey() == null ? List.of() : List.of(lesson.getVideoKey()));
    }

    /** {@code ids} must name every lesson of the course once, in the new order. */
    @Transactional
    List<CourseLesson> reorder(UUID courseId, List<UUID> ids) {
        lockCourse(courseId);
        List<CourseLesson> current = lessons.findByCourseIdOrderByPositionAscCreatedAtAsc(courseId);
        if (ids == null || ids.size() != current.size() || new HashSet<>(ids).size() != ids.size()) {
            throw ApiProblem.badRequest("lessonIds", "Danh sách bài phải gồm đủ các bài của khóa, mỗi bài một lần");
        }
        Map<UUID, CourseLesson> byId = current.stream().collect(Collectors.toMap(CourseLesson::getId, Function.identity()));
        List<CourseLesson> ordered = new ArrayList<>();
        for (UUID id : ids) {
            CourseLesson lesson = byId.get(id);
            if (lesson == null) {
                throw ApiProblem.badRequest("lessonIds", "Danh sách bài phải gồm đủ các bài của khóa, mỗi bài một lần");
            }
            lesson.move(ordered.size() + 1);
            ordered.add(lesson);
        }
        return ordered;
    }

    // Exercise

    Submitted submit(UUID lessonId, List<String> answers) {
        CourseLesson lesson = requireLesson(lessonId);
        GapFill exercise = GapFill.parse(lesson.getExerciseText());
        if (exercise.blanks() == 0) {
            throw ApiProblem.badRequest("answers", "Bài này chưa có bài tập");
        }
        GapFill.Marked marked = exercise.mark(answers);
        Stats before = statsOf(List.of(lesson)).get(lessonId);
        attempts.save(new CourseAttempt(UuidV7.next(), lessonId, marked.score(), marked.total(), toJson(answers),
                Instant.now(clock)));
        Stats best = statsOf(List.of(lesson)).get(lessonId);
        return new Submitted(marked, cups(marked.score(), marked.total()), best.cups(),
                best.cups() > (before == null ? 0 : before.cups()));
    }

    private String toJson(List<String> answers) {
        try {
            return json.writeValueAsString(answers);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private Course lockCourse(UUID id) {
        return courses.findForUpdate(id).orElseThrow(CourseService::courseGone);
    }

    private CourseLesson lockLesson(UUID id) {
        return lessons.findForUpdate(id).orElseThrow(CourseService::lessonGone);
    }

    private static ErrorResponseException courseGone() {
        return ApiProblem.notFound("Khóa học không còn tồn tại");
    }

    private static ErrorResponseException lessonGone() {
        return ApiProblem.notFound("Bài học không còn tồn tại");
    }

    private static CourseDraft parse(CourseDraft draft) {
        String title = required(draft.title(), "title", "Tên khóa học", MAX_TITLE);
        String level = optional(oneLine(draft.level()), "level", "Trình độ", MAX_LEVEL);
        String description = optional(draft.description(), "description", "Mô tả", MAX_DESCRIPTION);
        return new CourseDraft(title, level, description);
    }

    private static LessonDraft parse(LessonDraft draft) {
        String title = required(draft.title(), "title", "Tên bài học", MAX_TITLE);
        String exerciseTitle = optional(draft.exerciseTitle(), "exerciseTitle", "Đề bài", MAX_EXERCISE_TITLE);
        String text = optional(draft.exerciseText(), "exercise", "Bài tập", MAX_EXERCISE);
        GapFill.parse(text);
        return new LessonDraft(title, exerciseTitle, text);
    }

    private static String required(String value, String field, String name, int max) {
        String s = value == null ? "" : value.strip();
        if (s.isEmpty()) {
            throw ApiProblem.badRequest(field, name + " không được để trống");
        }
        return optional(s, field, name, max);
    }

    private static String optional(String value, String field, String name, int max) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String s = value.strip();
        if (s.length() > max) {
            throw ApiProblem.badRequest(field, name + " tối đa " + max + " ký tự");
        }
        return s;
    }

    private static String oneLine(String s) {
        return s == null ? null : s.replaceAll("(?U)\\s+", " ");
    }
}

package com.thanghub.course;

import com.thanghub.core.web.ApiProblem;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

/**
 * Courses for the learner (list, lessons, a lesson without its answers, hand-in) and for the owner who makes them.
 * Answers leave the server only in a marked hand-in and in {@code /source}, the editing view.
 */
@RestController
@RequestMapping("/api/v1/course")
class CourseController {
    record CourseBody(String title, String level, String description) {}

    record LessonBody(String title, String exerciseTitle, String exerciseText) {}

    record OrderBody(List<UUID> lessonIds) {}

    record AnswersBody(List<String> answers) {}

    record CourseView(UUID id, String title, String level, String description, String coverUrl, long lessonCount,
            int cups, int doneLessons, int gradedLessons, Instant createdAt) {}

    record LessonRow(UUID id, int position, String title, boolean hasVideo, int blanks, Integer bestScore,
            Integer total, long attempts, int cups) {}

    record AttemptView(int score, int total, List<GapFill.Result> results, int cups, int bestCups,
            boolean improved) {}

    record CourseDetail(CourseView course, List<LessonRow> lessons) {}

    record LessonView(UUID id, UUID courseId, int position, String title, String videoUrl, String exerciseTitle,
            List<GapFill.Part> parts, int blanks) {}

    record LessonSource(UUID id, UUID courseId, int position, String title, String videoName, Long videoSize,
            String exerciseTitle, String exerciseText) {}

    private final CourseService service;
    private final CourseFileService files;

    CourseController(CourseService service, CourseFileService files) {
        this.service = service;
        this.files = files;
    }

    // Courses

    @GetMapping("/courses")
    List<CourseView> list() {
        Map<UUID, Long> counts = service.lessonCounts();
        Map<UUID, CourseService.Progress> progress = service.progress();
        return service.list().stream()
                .map(c -> view(c, counts.getOrDefault(c.getId(), 0L), progress.get(c.getId()))).toList();
    }

    @PostMapping("/courses")
    @ResponseStatus(HttpStatus.CREATED)
    CourseView create(@RequestBody CourseBody body) {
        return view(service.create(draft(body)), 0, null);
    }

    @GetMapping("/courses/{id}")
    CourseDetail detail(@PathVariable UUID id) {
        Course course = service.require(id);
        List<CourseLesson> lessons = service.lessonsOf(id);
        Map<UUID, CourseService.Stats> stats = service.statsOf(lessons);
        List<LessonRow> rows = lessons.stream().map(l -> row(l, stats.get(l.getId()))).toList();
        return new CourseDetail(view(course, lessons.size(), service.progress().get(id)), rows);
    }

    @PutMapping("/courses/{id}")
    CourseView update(@PathVariable UUID id, @RequestBody CourseBody body) {
        Course course = service.update(id, draft(body));
        return view(course, service.lessonCounts().getOrDefault(id, 0L), service.progress().get(id));
    }

    @DeleteMapping("/courses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        files.deleteCourse(id);
    }

    @PutMapping(path = "/courses/{id}/cover", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    CourseView cover(@PathVariable UUID id, @RequestParam(required = false) MultipartFile file) {
        Course course = files.attachCover(id, file);
        return view(course, service.lessonCounts().getOrDefault(id, 0L), service.progress().get(id));
    }

    @PutMapping("/courses/{id}/order")
    List<LessonRow> order(@PathVariable UUID id, @RequestBody OrderBody body) {
        List<CourseLesson> lessons = service.reorder(id, body.lessonIds());
        Map<UUID, CourseService.Stats> stats = service.statsOf(lessons);
        return lessons.stream().map(l -> row(l, stats.get(l.getId()))).toList();
    }

    // Lessons

    @PostMapping("/courses/{id}/lessons")
    @ResponseStatus(HttpStatus.CREATED)
    LessonSource addLesson(@PathVariable UUID id, @RequestBody LessonBody body) {
        return source(service.addLesson(id, draft(body)));
    }

    @GetMapping("/lessons/{id}")
    LessonView lesson(@PathVariable UUID id) {
        CourseLesson lesson = service.requireLesson(id);
        GapFill exercise = GapFill.parse(lesson.getExerciseText());
        return new LessonView(lesson.getId(), lesson.getCourseId(), lesson.getPosition(), lesson.getTitle(),
                files.link(lesson.getVideoKey()), lesson.getExerciseTitle(), exercise.parts(), exercise.blanks());
    }

    @GetMapping("/lessons/{id}/source")
    LessonSource lessonSource(@PathVariable UUID id) {
        return source(service.requireLesson(id));
    }

    @PutMapping("/lessons/{id}")
    LessonSource updateLesson(@PathVariable UUID id, @RequestBody LessonBody body) {
        return source(service.updateLesson(id, draft(body)));
    }

    @DeleteMapping("/lessons/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteLesson(@PathVariable UUID id) {
        files.deleteLesson(id);
    }

    @PutMapping(path = "/lessons/{id}/video", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    LessonSource video(@PathVariable UUID id, @RequestParam(required = false) MultipartFile file) {
        return source(files.attachVideo(id, file));
    }

    @PostMapping("/lessons/{id}/attempts")
    AttemptView submit(@PathVariable UUID id, @RequestBody AnswersBody body) {
        CourseService.Submitted s = service.submit(id, body.answers());
        return new AttemptView(s.marked().score(), s.marked().total(), s.marked().results(), s.cups(), s.bestCups(),
                s.improved());
    }

    /** The servlet container refuses the upload before any method runs; say so about the right field. */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ProblemDetail tooLarge() {
        return ApiProblem.tooLarge("file", CourseFileService.UPLOAD_TOO_LARGE).getBody();
    }

    private CourseView view(Course c, long lessonCount, CourseService.Progress progress) {
        CourseService.Progress p = progress == null ? CourseService.Progress.NONE : progress;
        return new CourseView(c.getId(), c.getTitle(), c.getLevel(), c.getDescription(), files.link(c.getCoverKey()),
                lessonCount, p.cups(), p.done(), p.graded(), c.getCreatedAt());
    }

    private static LessonRow row(CourseLesson l, CourseService.Stats stats) {
        return new LessonRow(l.getId(), l.getPosition(), l.getTitle(), l.getVideoKey() != null,
                GapFill.parse(l.getExerciseText()).blanks(),
                stats == null ? null : stats.bestScore(), stats == null ? null : stats.total(),
                stats == null ? 0 : stats.attempts(), stats == null ? 0 : stats.cups());
    }

    private static LessonSource source(CourseLesson l) {
        return new LessonSource(l.getId(), l.getCourseId(), l.getPosition(), l.getTitle(), l.getVideoName(),
                l.getVideoSize(), l.getExerciseTitle(), l.getExerciseText());
    }

    private static CourseService.CourseDraft draft(CourseBody body) {
        return body == null ? new CourseService.CourseDraft(null, null, null)
                : new CourseService.CourseDraft(body.title(), body.level(), body.description());
    }

    private static CourseService.LessonDraft draft(LessonBody body) {
        return body == null ? new CourseService.LessonDraft(null, null, null)
                : new CourseService.LessonDraft(body.title(), body.exerciseTitle(), body.exerciseText());
    }
}

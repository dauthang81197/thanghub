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
 * Courses for the learner (parent courses, child courses, lessons with their parts, a part without its answers,
 * hand-in) and for the owner who makes them.
 * Answers leave the server only in a marked hand-in and in {@code /source}, the editing view.
 */
@RestController
@RequestMapping("/api/v1/course")
class CourseController {
    record CourseBody(UUID parentId, UUID subjectId, String title, String level, String description) {}

    record LessonBody(String title) {}

    record LessonsBody(List<String> titles) {}

    record PartBody(String title, String driveUrl, String pdfUrl, String exerciseTitle, String exerciseText) {}

    record OrderBody(List<UUID> lessonIds, List<UUID> partIds) {}

    record AnswersBody(List<String> answers) {}

    /** A course; {@code cups}, {@code doneParts} and {@code gradedParts} add up everything under it. */
    record SubjectBody(String name) {}

    record SubjectView(UUID id, String name, long courseCount) {}

    record CourseView(UUID id, UUID parentId, UUID subjectId, String title, String level, String description, String coverUrl,
            long childCount, long lessonCount, int cups, int doneParts, int gradedParts, Instant createdAt) {}

    record Crumb(UUID id, String title) {}

    record PartRow(UUID id, int position, String title, boolean hasVideo, boolean hasPdf, int blanks, Integer bestScore, Integer total,
            long attempts, int cups) {}

    /** A document attached to a lesson; {@code url} opens it on Google Drive. */
    record DocumentRow(UUID id, String title, String url, String driveUrl) {}

    record GenerateBody(String pdfUrl) {}

    record DocumentBody(String title, String driveUrl) {}

    record LessonRow(UUID id, int position, String title, List<PartRow> parts, List<DocumentRow> documents) {}

    /** A parent course has {@code children}, a child course has {@code lessons}; {@code parent} is the way back. */
    record CourseDetail(CourseView course, Crumb parent, List<CourseView> children, List<LessonRow> lessons) {}

    record LessonDetail(LessonRow lesson, Crumb course, Crumb parent) {}

    record PartView(UUID id, UUID lessonId, UUID courseId, int position, String title, String videoUrl,
            String driveEmbedUrl, String pdfEmbedUrl, String pdfUrl, String exerciseTitle, List<GapFill.Part> parts,
            int blanks) {}

    record PartSource(UUID id, UUID lessonId, int position, String title, String videoName, Long videoSize,
            String driveUrl, String pdfUrl, String exerciseTitle, String exerciseText) {}

    record AttemptView(int score, int total, List<GapFill.Result> results, int cups, int bestCups,
            boolean improved) {}

    private final CourseService service;
    private final CourseFileService files;

    private final ExerciseGenerator generator;

    CourseController(CourseService service, CourseFileService files, ExerciseGenerator generator) {
        this.service = service;
        this.files = files;
        this.generator = generator;
    }

    // Subjects

    @GetMapping("/subjects")
    List<SubjectView> subjects() {
        Map<UUID, Long> counts = service.courseCounts();
        return service.subjects().stream().map(s -> subject(s, counts.getOrDefault(s.getId(), 0L))).toList();
    }

    @PostMapping("/subjects")
    @ResponseStatus(HttpStatus.CREATED)
    SubjectView addSubject(@RequestBody SubjectBody body) {
        return subject(service.addSubject(body == null ? null : body.name()), 0);
    }

    @PutMapping("/subjects/{id}")
    SubjectView renameSubject(@PathVariable UUID id, @RequestBody SubjectBody body) {
        CourseSubject s = service.renameSubject(id, body == null ? null : body.name());
        return subject(s, service.courseCounts().getOrDefault(id, 0L));
    }

    @DeleteMapping("/subjects/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteSubject(@PathVariable UUID id) {
        service.deleteSubject(id);
    }

    private static SubjectView subject(CourseSubject s, long courseCount) {
        return new SubjectView(s.getId(), s.getName(), courseCount);
    }

    // Courses

    @GetMapping("/courses")
    List<CourseView> list() {
        Counts counts = counts();
        return service.parents().stream().map(c -> view(c, counts)).toList();
    }

    @PostMapping("/courses")
    @ResponseStatus(HttpStatus.CREATED)
    CourseView create(@RequestBody CourseBody body) {
        return view(service.create(draft(body)), counts());
    }

    @GetMapping("/courses/{id}")
    CourseDetail detail(@PathVariable UUID id) {
        Course course = service.require(id);
        Counts counts = counts();
        if (course.getParentId() == null) {
            return new CourseDetail(view(course, counts), null,
                    service.childrenOf(id).stream().map(c -> view(c, counts)).toList(), List.of());
        }
        Course parent = service.require(course.getParentId());
        return new CourseDetail(view(course, counts), new Crumb(parent.getId(), parent.getTitle()), List.of(),
                lessonRows(service.lessonsOf(id)));
    }

    @PutMapping("/courses/{id}")
    CourseView update(@PathVariable UUID id, @RequestBody CourseBody body) {
        return view(service.update(id, draft(body)), counts());
    }

    @DeleteMapping("/courses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID id) {
        files.deleteCourse(id);
    }

    @PutMapping(path = "/courses/{id}/cover", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    CourseView cover(@PathVariable UUID id, @RequestParam(required = false) MultipartFile file) {
        return view(files.attachCover(id, file), counts());
    }

    @PutMapping("/courses/{id}/order")
    List<LessonRow> orderLessons(@PathVariable UUID id, @RequestBody OrderBody body) {
        return lessonRows(service.reorderLessons(id, body.lessonIds()));
    }

    // Lessons

    @PostMapping("/courses/{id}/lessons")
    @ResponseStatus(HttpStatus.CREATED)
    LessonRow addLesson(@PathVariable UUID id, @RequestBody LessonBody body) {
        return lessonRows(List.of(service.addLesson(id, body == null ? null : body.title()))).get(0);
    }

    @PostMapping("/courses/{id}/lessons/bulk")
    @ResponseStatus(HttpStatus.CREATED)
    List<LessonRow> addLessons(@PathVariable UUID id, @RequestBody LessonsBody body) {
        return lessonRows(service.addLessons(id, body == null ? null : body.titles()));
    }

    @GetMapping("/lessons/{id}")
    LessonDetail lesson(@PathVariable UUID id) {
        CourseLesson lesson = service.requireLesson(id);
        Course course = service.require(lesson.getCourseId());
        Course parent = service.require(course.getParentId());
        return new LessonDetail(lessonRows(List.of(lesson)).get(0), new Crumb(course.getId(), course.getTitle()),
                new Crumb(parent.getId(), parent.getTitle()));
    }

    @PutMapping("/lessons/{id}")
    LessonRow renameLesson(@PathVariable UUID id, @RequestBody LessonBody body) {
        return lessonRows(List.of(service.renameLesson(id, body == null ? null : body.title()))).get(0);
    }

    @DeleteMapping("/lessons/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteLesson(@PathVariable UUID id) {
        files.deleteLesson(id);
    }

    @PutMapping("/lessons/{id}/order")
    List<PartRow> orderParts(@PathVariable UUID id, @RequestBody OrderBody body) {
        return partRows(service.reorderParts(id, body.partIds()));
    }

    // Documents attached to a lesson

    @PostMapping("/lessons/{id}/documents")
    @ResponseStatus(HttpStatus.CREATED)
    DocumentRow addDocument(@PathVariable UUID id, @RequestBody DocumentBody body) {
        return document(service.addDocument(id, body == null ? null : body.title(), body == null ? null : body.driveUrl()));
    }

    @PutMapping("/documents/{id}")
    DocumentRow updateDocument(@PathVariable UUID id, @RequestBody DocumentBody body) {
        return document(service.updateDocument(id, body == null ? null : body.title(), body == null ? null : body.driveUrl()));
    }

    @DeleteMapping("/documents/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteDocument(@PathVariable UUID id) {
        service.deleteDocument(id);
    }

    // Parts

    @PostMapping("/lessons/{id}/parts")
    @ResponseStatus(HttpStatus.CREATED)
    PartSource addPart(@PathVariable UUID id, @RequestBody PartBody body) {
        return source(service.addPart(id, draft(body)));
    }

    @PostMapping("/lessons/{id}/parts/bulk")
    @ResponseStatus(HttpStatus.CREATED)
    List<PartRow> addParts(@PathVariable UUID id, @RequestBody LessonsBody body) {
        return partRows(service.addParts(id, body == null ? null : body.titles()));
    }

    /** Writes an exercise from a Drive PDF with the AI, for the form to show; nothing is saved. */
    @PostMapping("/exercise/generate")
    ExerciseGenerator.Draft generate(@RequestBody GenerateBody body) {
        return generator.generate(body == null ? null : body.pdfUrl());
    }

    @GetMapping("/parts/{id}")
    PartView part(@PathVariable UUID id) {
        CoursePart part = service.requirePart(id);
        GapFill exercise = GapFill.parse(part.getExerciseText());
        CourseLesson lesson = service.requireLesson(part.getLessonId());
        return new PartView(part.getId(), part.getLessonId(), lesson.getCourseId(), part.getPosition(), part.getTitle(),
                files.link(part.getVideoKey()), embed(part.getDriveId()), embed(part.getPdfDriveId()),
                view(part.getPdfDriveId()), part.getExerciseTitle(), exercise.parts(), exercise.blanks());
    }

    @GetMapping("/parts/{id}/source")
    PartSource partSource(@PathVariable UUID id) {
        return source(service.requirePart(id));
    }

    @PutMapping("/parts/{id}")
    PartSource updatePart(@PathVariable UUID id, @RequestBody PartBody body) {
        return source(service.updatePart(id, draft(body)));
    }

    @DeleteMapping("/parts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deletePart(@PathVariable UUID id) {
        files.deletePart(id);
    }

    @PutMapping(path = "/parts/{id}/video", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    PartSource video(@PathVariable UUID id, @RequestParam(required = false) MultipartFile file) {
        return source(files.attachVideo(id, file));
    }

    @PostMapping("/parts/{id}/attempts")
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

    /** Counts and progress read once, for the courses of one response. */
    private record Counts(Map<UUID, Long> children, Map<UUID, Long> lessons, Map<UUID, CourseService.Progress> progress) {}

    private Counts counts() {
        return new Counts(service.childCounts(), service.lessonCounts(), service.progress());
    }

    private CourseView view(Course c, Counts counts) {
        CourseService.Progress p = counts.progress().getOrDefault(c.getId(), CourseService.Progress.NONE);
        return new CourseView(c.getId(), c.getParentId(), c.getSubjectId(), c.getTitle(), c.getLevel(), c.getDescription(),
                files.link(c.getCoverKey()), counts.children().getOrDefault(c.getId(), 0L),
                counts.lessons().getOrDefault(c.getId(), 0L), p.cups(), p.done(), p.graded(), c.getCreatedAt());
    }

    private List<LessonRow> lessonRows(List<CourseLesson> lessons) {
        Map<UUID, List<CoursePart>> byLesson = service.partsOf(lessons);
        Map<UUID, List<CourseLessonFile>> documents = service.documentsOf(lessons);
        Map<UUID, CourseService.Stats> stats =
                service.statsOf(byLesson.values().stream().flatMap(List::stream).toList());
        return lessons.stream().map(l -> new LessonRow(l.getId(), l.getPosition(), l.getTitle(),
                byLesson.getOrDefault(l.getId(), List.of()).stream().map(p -> row(p, stats.get(p.getId()))).toList(),
                documents.getOrDefault(l.getId(), List.of()).stream().map(CourseController::document).toList()))
                .toList();
    }

    private static DocumentRow document(CourseLessonFile f) {
        String url = "https://drive.google.com/file/d/" + f.getDriveId() + "/view";
        return new DocumentRow(f.getId(), f.getTitle(), url, url);
    }

    private List<PartRow> partRows(List<CoursePart> parts) {
        Map<UUID, CourseService.Stats> stats = service.statsOf(parts);
        return parts.stream().map(p -> row(p, stats.get(p.getId()))).toList();
    }

    private static PartRow row(CoursePart p, CourseService.Stats stats) {
        return new PartRow(p.getId(), p.getPosition(), p.getTitle(), p.getVideoKey() != null || p.getDriveId() != null,
                p.getPdfDriveId() != null, GapFill.parse(p.getExerciseText()).blanks(),
                stats == null ? null : stats.bestScore(), stats == null ? null : stats.total(),
                stats == null ? 0 : stats.attempts(), stats == null ? 0 : stats.cups());
    }

    private static PartSource source(CoursePart p) {
        return new PartSource(p.getId(), p.getLessonId(), p.getPosition(), p.getTitle(), p.getVideoName(),
                p.getVideoSize(), view(p.getDriveId()), view(p.getPdfDriveId()),
                p.getExerciseTitle(), p.getExerciseText());
    }

    private static String view(String driveId) {
        return driveId == null ? null : "https://drive.google.com/file/d/" + driveId + "/view";
    }

    private static String embed(String driveId) {
        return driveId == null ? null : "https://drive.google.com/file/d/" + driveId + "/preview";
    }

    private static CourseService.CourseDraft draft(CourseBody body) {
        return body == null ? new CourseService.CourseDraft(null, null, null, null, null)
                : new CourseService.CourseDraft(body.parentId(), body.subjectId(), body.title(), body.level(), body.description());
    }

    private static CourseService.PartDraft draft(PartBody body) {
        return body == null ? new CourseService.PartDraft(null, null, null, null, null)
                : new CourseService.PartDraft(body.title(), body.driveUrl(), body.pdfUrl(), body.exerciseTitle(), body.exerciseText());
    }
}

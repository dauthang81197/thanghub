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

/**
 * Courses, their lessons and the parts of each in order, and the hand-ins of the exercises. A parent course holds
 * child courses; a child holds lessons. Files are {@link CourseFileService}'s.
 */
@Service
class CourseService {
    private static final int MAX_TITLE = 200;
    private static final int MAX_LEVEL = 60;
    private static final int MAX_SUBJECT = 100;
    private static final int MAX_DESCRIPTION = 2000;
    private static final int MAX_EXERCISE_TITLE = 300;
    private static final int MAX_EXERCISE = 20000;

    record CourseDraft(UUID parentId, UUID subjectId, String title, String level, String description) {}

    record PartDraft(String title, String driveUrl, String pdfUrl, String exerciseTitle, String exerciseText) {}

    record Stats(int bestScore, int total, long attempts, int cups) {}

    /** A course's cups and how many of its exercise parts are done; parts without blanks cannot earn a cup. */
    record Progress(int cups, int done, int graded) {
        static final Progress NONE = new Progress(0, 0, 0);

        Progress plus(Progress other) {
            return new Progress(cups + other.cups, done + other.done, graded + other.graded);
        }
    }

    /** What a hand-in earned, and what the part holds now (cups never go down). */
    record Submitted(GapFill.Marked marked, int cups, int bestCups, boolean improved) {}

    /** The file keys a removal leaves behind, for the caller to discard once it is committed. */
    record Removed(List<String> keys) {}

    private final CourseRepository courses;
    private final CourseSubjectRepository subjects;
    private final CourseLessonRepository lessons;
    private final CoursePartRepository parts;
    private final CourseAttemptRepository attempts;
    private final CourseLessonFileRepository documents;
    private final ObjectMapper json;
    private final Clock clock;

    CourseService(CourseRepository courses, CourseSubjectRepository subjects, CourseLessonRepository lessons, CoursePartRepository parts,
            CourseAttemptRepository attempts, CourseLessonFileRepository documents, ObjectMapper json, Clock clock) {
        this.courses = courses;
        this.subjects = subjects;
        this.lessons = lessons;
        this.parts = parts;
        this.attempts = attempts;
        this.documents = documents;
        this.json = json;
        this.clock = clock;
    }

    // Subjects

    List<CourseSubject> subjects() {
        return subjects.findAllByOrderByCreatedAtAsc();
    }

    /** Parent courses in each subject, for the lists. */
    Map<UUID, Long> courseCounts() {
        return courses.findByParentIdIsNullOrderByCreatedAtAsc().stream().filter(c -> c.getSubjectId() != null)
                .collect(Collectors.groupingBy(Course::getSubjectId, Collectors.counting()));
    }

    @Transactional
    CourseSubject addSubject(String name) {
        String n = required(oneLine(name), "name", "Tên môn học", MAX_SUBJECT);
        if (subjects.existsByNameIgnoreCase(n)) {
            throw ApiProblem.conflict("name", "Đã có môn học tên này");
        }
        return subjects.save(new CourseSubject(UuidV7.next(), n, Instant.now(clock)));
    }

    @Transactional
    CourseSubject renameSubject(UUID id, String name) {
        CourseSubject subject = subjects.findById(id).orElseThrow(CourseService::subjectGone);
        String n = required(oneLine(name), "name", "Tên môn học", MAX_SUBJECT);
        if (subjects.existsByNameIgnoreCaseAndIdNot(n, id)) {
            throw ApiProblem.conflict("name", "Đã có môn học tên này");
        }
        subject.rename(n);
        return subjects.save(subject);
    }

    /** A subject with courses is kept: they would be left without one. */
    @Transactional
    void deleteSubject(UUID id) {
        CourseSubject subject = subjects.findById(id).orElseThrow(CourseService::subjectGone);
        if (courses.countBySubjectId(id) > 0) {
            throw ApiProblem.conflict("subject", "Môn học còn khóa học, hãy chuyển hoặc xóa các khóa đó trước");
        }
        subjects.delete(subject);
    }

    private UUID requireSubject(UUID id) {
        if (id == null) {
            throw ApiProblem.badRequest("subjectId", "Hãy chọn môn học");
        }
        if (!subjects.existsById(id)) {
            throw ApiProblem.badRequest("subjectId", "Môn học không còn tồn tại");
        }
        return id;
    }

    private static ErrorResponseException subjectGone() {
        return ApiProblem.notFound("Môn học không còn tồn tại");
    }

    // Courses

    /** The parent courses, which is what the catalog shows. */
    List<Course> parents() {
        return courses.findByParentIdIsNullOrderByCreatedAtAsc();
    }

    List<Course> childrenOf(UUID parentId) {
        return courses.findByParentIdOrderByCreatedAtAsc(parentId);
    }

    /** Child courses of each parent, and lessons of each child, as counts for the views. */
    Map<UUID, Long> childCounts() {
        return courses.findAll().stream().filter(c -> c.getParentId() != null)
                .collect(Collectors.groupingBy(Course::getParentId, Collectors.counting()));
    }

    Map<UUID, Long> lessonCounts() {
        Map<UUID, Long> perChild = lessons.findAll().stream()
                .collect(Collectors.groupingBy(CourseLesson::getCourseId, Collectors.counting()));
        Map<UUID, Long> counts = new java.util.HashMap<>(perChild);
        for (Course c : courses.findAll()) {
            if (c.getParentId() != null) {
                counts.merge(c.getParentId(), perChild.getOrDefault(c.getId(), 0L), Long::sum);
            }
        }
        return counts;
    }

    Course create(CourseDraft draft) {
        CourseDraft d = parse(draft);
        if (d.parentId() != null) {
            Course parent = courses.findById(d.parentId()).orElseThrow(CourseService::courseGone);
            if (parent.getParentId() != null) {
                throw ApiProblem.badRequest("parentId", "Khóa con không chứa được khóa con khác");
            }
        }
        // a child belongs to its parent's subject; only a parent names one
        UUID subject = d.parentId() == null ? requireSubject(d.subjectId()) : null;
        return courses.save(new Course(UuidV7.next(), d.parentId(), subject, d.title(), d.level(), d.description(),
                Instant.now(clock)));
    }

    @Transactional
    Course update(UUID id, CourseDraft draft) {
        Course course = lockCourse(id);
        CourseDraft d = parse(draft);
        course.update(course.getParentId() == null ? requireSubject(d.subjectId()) : null, d.title(), d.level(),
                d.description());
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

    /** Removes the course with everything under it; the keys are every cover and video that went with it. */
    @Transactional
    Removed deleteCourse(UUID id) {
        Course course = lockCourse(id);
        List<Course> all = new ArrayList<>(List.of(course));
        all.addAll(courses.findByParentIdOrderByCreatedAtAsc(id));
        List<String> keys = new ArrayList<>();
        for (Course c : all) {
            if (c.getCoverKey() != null) {
                keys.add(c.getCoverKey());
            }
        }
        List<UUID> lessonIds = lessons.findByCourseIdIn(all.stream().map(Course::getId).toList()).stream()
                .map(CourseLesson::getId).toList();
        keys.addAll(videoKeys(lessonIds));
        courses.delete(course);
        return new Removed(keys);
    }

    private List<String> videoKeys(List<UUID> lessonIds) {
        return lessonIds.isEmpty() ? List.of()
                : parts.findByLessonIdIn(lessonIds).stream().map(CoursePart::getVideoKey).filter(k -> k != null).toList();
    }

    // Lessons

    List<CourseLesson> lessonsOf(UUID courseId) {
        require(courseId);
        return lessons.findByCourseIdOrderByPositionAscCreatedAtAsc(courseId);
    }

    CourseLesson requireLesson(UUID id) {
        return lessons.findById(id).orElseThrow(CourseService::lessonGone);
    }

    /** The parts of each lesson, in order. */
    Map<UUID, List<CoursePart>> partsOf(List<CourseLesson> of) {
        if (of.isEmpty()) {
            return Map.of();
        }
        return parts.findByLessonIdIn(of.stream().map(CourseLesson::getId).toList()).stream()
                .sorted(java.util.Comparator.comparingInt(CoursePart::getPosition).thenComparing(CoursePart::getCreatedAt))
                .collect(Collectors.groupingBy(CoursePart::getLessonId));
    }

    /** A new lesson goes last. Only a child course holds lessons; the course is locked so positions never clash. */
    @Transactional
    CourseLesson addLesson(UUID courseId, String title) {
        Course course = lockCourse(courseId);
        if (course.getParentId() == null) {
            throw ApiProblem.badRequest("courseId", "Chỉ khóa con mới có bài học; hãy tạo một khóa con trước");
        }
        String t = required(title, "title", "Tên bài học", MAX_TITLE);
        return lessons.save(new CourseLesson(UuidV7.next(), courseId, lessons.lastPosition(courseId) + 1, t,
                Instant.now(clock)));
    }

    static final int MAX_BULK = 100;

    /** Many lessons at once, last in the given order; all of them or none. */
    @Transactional
    List<CourseLesson> addLessons(UUID courseId, List<String> titles) {
        if (titles == null || titles.isEmpty()) {
            throw ApiProblem.badRequest("titles", "Hãy nhập ít nhất một tên bài học");
        }
        if (titles.size() > MAX_BULK) {
            throw ApiProblem.badRequest("titles", "Thêm tối đa " + MAX_BULK + " bài một lần");
        }
        Course course = lockCourse(courseId);
        if (course.getParentId() == null) {
            throw ApiProblem.badRequest("courseId", "Chỉ khóa con mới có bài học; hãy tạo một khóa con trước");
        }
        int position = lessons.lastPosition(courseId);
        List<CourseLesson> made = new java.util.ArrayList<>();
        for (int i = 0; i < titles.size(); i++) {
            String t = required(titles.get(i), "titles", "Tên bài học thứ " + (i + 1), MAX_TITLE);
            made.add(new CourseLesson(UuidV7.next(), courseId, ++position, t, Instant.now(clock)));
        }
        return lessons.saveAll(made);
    }

    // Documents attached to a lesson

    /** The documents of each lesson, in order. */
    Map<UUID, List<CourseLessonFile>> documentsOf(List<CourseLesson> of) {
        if (of.isEmpty()) {
            return Map.of();
        }
        return documents.findByLessonIdIn(of.stream().map(CourseLesson::getId).toList()).stream()
                .sorted(java.util.Comparator.comparingInt(CourseLessonFile::getPosition).thenComparing(CourseLessonFile::getCreatedAt))
                .collect(Collectors.groupingBy(CourseLessonFile::getLessonId));
    }

    /** A new document goes last in its lesson. The link must be a Google Drive file. */
    @Transactional
    CourseLessonFile addDocument(UUID lessonId, String title, String driveUrl) {
        lockLesson(lessonId);
        String t = required(title, "title", "Tên tài liệu", MAX_TITLE);
        return documents.save(new CourseLessonFile(UuidV7.next(), lessonId, documents.lastPosition(lessonId) + 1, t,
                documentId(driveUrl), Instant.now(clock)));
    }

    @Transactional
    CourseLessonFile updateDocument(UUID id, String title, String driveUrl) {
        CourseLessonFile file = documents.findForUpdate(id).orElseThrow(CourseService::documentGone);
        file.update(required(title, "title", "Tên tài liệu", MAX_TITLE), documentId(driveUrl));
        return documents.save(file);
    }

    @Transactional
    void deleteDocument(UUID id) {
        documents.delete(documents.findForUpdate(id).orElseThrow(CourseService::documentGone));
    }

    private static String documentId(String driveUrl) {
        String id = driveId(driveUrl, "tài liệu");
        if (id == null) {
            throw ApiProblem.badRequest("driveUrl", "Hãy dán link Google Drive của tài liệu");
        }
        return id;
    }

    private static ErrorResponseException documentGone() {
        return ApiProblem.notFound("Tài liệu không còn tồn tại");
    }

    @Transactional
    CourseLesson renameLesson(UUID id, String title) {
        CourseLesson lesson = lockLesson(id);
        lesson.rename(required(title, "title", "Tên bài học", MAX_TITLE));
        return lessons.save(lesson);
    }

    /** The others close the gap, so the numbers stay 1, 2, 3. */
    @Transactional
    Removed deleteLesson(UUID id) {
        CourseLesson found = requireLesson(id);
        lockCourse(found.getCourseId());
        CourseLesson lesson = lockLesson(id);
        List<String> keys = videoKeys(List.of(id));
        lessons.delete(lesson);
        lessons.flush();
        int position = 1;
        for (CourseLesson rest : lessons.findByCourseIdOrderByPositionAscCreatedAtAsc(lesson.getCourseId())) {
            rest.move(position++);
        }
        return new Removed(keys);
    }

    /** {@code ids} must name every lesson of the course once, in the new order. */
    @Transactional
    List<CourseLesson> reorderLessons(UUID courseId, List<UUID> ids) {
        lockCourse(courseId);
        List<CourseLesson> current = lessons.findByCourseIdOrderByPositionAscCreatedAtAsc(courseId);
        List<CourseLesson> ordered = new ArrayList<>();
        for (UUID id : checkOrder(ids, current.stream().map(CourseLesson::getId).toList(), "lessonIds", "bài học")) {
            CourseLesson lesson = current.stream().filter(l -> l.getId().equals(id)).findFirst().orElseThrow();
            lesson.move(ordered.size() + 1);
            ordered.add(lesson);
        }
        return ordered;
    }

    // Parts

    List<CoursePart> partsOfLesson(UUID lessonId) {
        requireLesson(lessonId);
        return parts.findByLessonIdOrderByPositionAscCreatedAtAsc(lessonId);
    }

    CoursePart requirePart(UUID id) {
        return parts.findById(id).orElseThrow(CourseService::partGone);
    }

    /** A new part goes last in its lesson. */
    @Transactional
    CoursePart addPart(UUID lessonId, PartDraft draft) {
        lockLesson(lessonId);
        PartDraft d = parse(draft);
        return parts.save(new CoursePart(UuidV7.next(), lessonId, parts.lastPosition(lessonId) + 1, d.title(),
                d.driveUrl(), d.pdfUrl(), d.exerciseTitle(), d.exerciseText(), Instant.now(clock)));
    }

    /** Many parts at once, last in the lesson in the given order, each with a title only; all of them or none. */
    @Transactional
    List<CoursePart> addParts(UUID lessonId, List<String> titles) {
        if (titles == null || titles.isEmpty()) {
            throw ApiProblem.badRequest("titles", "Hãy nhập ít nhất một tên part");
        }
        if (titles.size() > MAX_BULK) {
            throw ApiProblem.badRequest("titles", "Thêm tối đa " + MAX_BULK + " part một lần");
        }
        lockLesson(lessonId);
        int position = parts.lastPosition(lessonId);
        List<CoursePart> made = new java.util.ArrayList<>();
        for (int i = 0; i < titles.size(); i++) {
            String t = required(titles.get(i), "titles", "Tên part thứ " + (i + 1), MAX_TITLE);
            made.add(new CoursePart(UuidV7.next(), lessonId, ++position, t, null, null, null, null, Instant.now(clock)));
        }
        return parts.saveAll(made);
    }

    @Transactional
    CoursePart updatePart(UUID id, PartDraft draft) {
        CoursePart part = lockPart(id);
        PartDraft d = parse(draft);
        part.update(d.title(), d.driveUrl(), d.pdfUrl(), d.exerciseTitle(), d.exerciseText());
        return parts.save(part);
    }

    /** Points the part at a video already stored; returns the key of the one it had, or null. */
    @Transactional
    String replaceVideo(UUID id, String key, String name, long size) {
        CoursePart part = lockPart(id);
        String old = part.getVideoKey();
        part.video(key, name, size);
        return old;
    }

    @Transactional
    Removed deletePart(UUID id) {
        CoursePart found = requirePart(id);
        lockLesson(found.getLessonId());
        CoursePart part = lockPart(id);
        parts.delete(part);
        parts.flush();
        int position = 1;
        for (CoursePart rest : parts.findByLessonIdOrderByPositionAscCreatedAtAsc(part.getLessonId())) {
            rest.move(position++);
        }
        return new Removed(part.getVideoKey() == null ? List.of() : List.of(part.getVideoKey()));
    }

    /** {@code ids} must name every part of the lesson once, in the new order. */
    @Transactional
    List<CoursePart> reorderParts(UUID lessonId, List<UUID> ids) {
        lockLesson(lessonId);
        List<CoursePart> current = parts.findByLessonIdOrderByPositionAscCreatedAtAsc(lessonId);
        List<CoursePart> ordered = new ArrayList<>();
        for (UUID id : checkOrder(ids, current.stream().map(CoursePart::getId).toList(), "partIds", "part")) {
            CoursePart part = current.stream().filter(p -> p.getId().equals(id)).findFirst().orElseThrow();
            part.move(ordered.size() + 1);
            ordered.add(part);
        }
        return ordered;
    }

    private static List<UUID> checkOrder(List<UUID> ids, List<UUID> current, String field, String what) {
        if (ids == null || ids.size() != current.size() || new HashSet<>(ids).size() != ids.size()
                || !new HashSet<>(current).containsAll(ids)) {
            throw ApiProblem.badRequest(field, "Danh sách " + what + " phải gồm đủ các " + what + ", mỗi cái một lần");
        }
        return ids;
    }

    // Hand-ins, cups, progress

    Map<UUID, Stats> statsOf(List<CoursePart> of) {
        if (of.isEmpty()) {
            return Map.of();
        }
        // The best hand-in keeps its own total: an exercise edited since then may have a different number of blanks.
        Map<UUID, List<CourseAttempt>> byPart = attempts.findByPartIdIn(of.stream().map(CoursePart::getId).toList())
                .stream().collect(Collectors.groupingBy(CourseAttempt::getPartId));
        Map<UUID, Stats> stats = new java.util.HashMap<>();
        byPart.forEach((partId, list) -> {
            CourseAttempt best = list.stream()
                    .max(java.util.Comparator.comparingDouble((CourseAttempt a) -> (double) a.getScore() / a.getTotal())
                            .thenComparingInt(CourseAttempt::getScore))
                    .orElseThrow();
            stats.put(partId, new Stats(best.getScore(), best.getTotal(), list.size(), cups(best.getScore(), best.getTotal())));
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

    /** Cups and finished parts of every course by id: a child from its lessons, a parent from its children. */
    Map<UUID, Progress> progress() {
        List<CoursePart> all = parts.findAll();
        Map<UUID, Stats> stats = statsOf(all);
        Map<UUID, UUID> courseOfLesson = lessons.findAll().stream()
                .collect(Collectors.toMap(CourseLesson::getId, CourseLesson::getCourseId));
        Map<UUID, Progress> result = new java.util.HashMap<>();
        for (CoursePart part : all) {
            UUID course = courseOfLesson.get(part.getLessonId());
            if (course == null || GapFill.parse(part.getExerciseText()).blanks() == 0) {
                continue;
            }
            Stats s = stats.get(part.getId());
            int cups = s == null ? 0 : s.cups();
            result.merge(course, new Progress(cups, cups > 0 ? 1 : 0, 1), Progress::plus);
        }
        for (Course c : courses.findAll()) {
            Progress own = result.get(c.getId());
            if (c.getParentId() != null && own != null) {
                result.merge(c.getParentId(), own, Progress::plus);
            }
        }
        return result;
    }

    Submitted submit(UUID partId, List<String> answers) {
        CoursePart part = requirePart(partId);
        GapFill exercise = GapFill.parse(part.getExerciseText());
        if (exercise.blanks() == 0) {
            throw ApiProblem.badRequest("answers", "Part này chưa có bài tập");
        }
        GapFill.Marked marked = exercise.mark(answers);
        Stats before = statsOf(List.of(part)).get(partId);
        attempts.save(new CourseAttempt(UuidV7.next(), partId, marked.score(), marked.total(), toJson(answers),
                Instant.now(clock)));
        Stats best = statsOf(List.of(part)).get(partId);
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

    private CoursePart lockPart(UUID id) {
        return parts.findForUpdate(id).orElseThrow(CourseService::partGone);
    }

    private static ErrorResponseException courseGone() {
        return ApiProblem.notFound("Khóa học không còn tồn tại");
    }

    private static ErrorResponseException lessonGone() {
        return ApiProblem.notFound("Bài học không còn tồn tại");
    }

    private static ErrorResponseException partGone() {
        return ApiProblem.notFound("Part không còn tồn tại");
    }

    private static CourseDraft parse(CourseDraft draft) {
        String title = required(draft.title(), "title", "Tên khóa học", MAX_TITLE);
        String level = optional(oneLine(draft.level()), "level", "Trình độ", MAX_LEVEL);
        String description = optional(draft.description(), "description", "Mô tả", MAX_DESCRIPTION);
        return new CourseDraft(draft.parentId(), draft.subjectId(), title, level, description);
    }

    private static PartDraft parse(PartDraft draft) {
        String title = required(draft.title(), "title", "Tên part", MAX_TITLE);
        String exerciseTitle = optional(draft.exerciseTitle(), "exerciseTitle", "Đề bài", MAX_EXERCISE_TITLE);
        String text = optional(draft.exerciseText(), "exercise", "Bài tập", MAX_EXERCISE);
        GapFill.parse(text);
        return new PartDraft(title, driveId(draft.driveUrl()), pdfId(draft.pdfUrl()), exerciseTitle, text);
    }

    private static final java.util.regex.Pattern DRIVE_FILE = java.util.regex.Pattern.compile(
            "^https://(?:drive|docs)\\.google\\.com/(?:file/d/|(?:open|uc)\\?(?:[^#]*&)?id=)([A-Za-z0-9_-]{10,100})(?:[/?&#].*)?$");

    /** The file id out of a Drive share link, or null when the link is blank; anything else is not a Drive file. */
    /** The id of a Drive PDF link, or null when blank; its own field in the error so the form can show it. */
    static String pdfId(String url) {
        try {
            return driveId(url, "PDF");
        } catch (ErrorResponseException e) {
            throw ApiProblem.badRequest("pdfUrl", "Link Google Drive không đúng, hãy dán link chia sẻ của file PDF");
        }
    }

    static String driveId(String url) {
        return driveId(url, "video");
    }

    static String driveId(String url, String what) {
        String s = url == null ? "" : url.strip();
        if (s.isEmpty()) {
            return null;
        }
        java.util.regex.Matcher m = DRIVE_FILE.matcher(s);
        if (!m.matches()) {
            throw ApiProblem.badRequest("driveUrl", "Link Google Drive không đúng, hãy dán link chia sẻ của file " + what);
        }
        return m.group(1);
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

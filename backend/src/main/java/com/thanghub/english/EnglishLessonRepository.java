package com.thanghub.english;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

interface EnglishLessonRepository extends JpaRepository<EnglishLesson, UUID> {
    /** Column-only writes: saving a whole stale entity would put old values back over a pass or a link. */
    @Transactional
    @Modifying
    @Query("update EnglishLesson l set l.sessionId = :session where l.id = :id and l.sessionId is null")
    int assignSession(UUID id, UUID session);

    @Transactional
    @Modifying
    @Query("update EnglishLesson l set l.sessionId = :to where l.id = :id and l.sessionId = :from and l.passedAt is null")
    int moveSession(UUID id, UUID from, UUID to);

    @Transactional
    @Modifying
    @Query("update EnglishLesson l set l.taskId = :task where l.id = :id")
    int assignTask(UUID id, UUID task);

    /** Only the first pass counts: 1 when this call made the lesson passed, 0 when it already was. */
    @Transactional
    @Modifying
    @Query("update EnglishLesson l set l.passedAt = :at where l.id = :id and l.passedAt is null and l.regenerating = false and l.version = :version")
    int markPassed(UUID id, Instant at, int version);

    @Transactional
    @Modifying
    @Query("update EnglishLesson l set l.taskDoneAt = :at where l.id = :id")
    int markTaskDone(UUID id, Instant at);

    @Query("select l from EnglishLesson l where l.passedAt is not null and l.taskId is not null and l.taskDoneAt is null")
    List<EnglishLesson> findPassedWithOpenTask();

    /** Claims the rewrite: 1 when this call started it, 0 when one is already running. */
    @Transactional
    @Modifying
    @Query("update EnglishLesson l set l.regenerating = true where l.id = :id and l.regenerating = false and l.passedAt is null and l.status = 'ready'")
    int startRegenerating(UUID id);

    @Transactional
    @Modifying
    @Query("update EnglishLesson l set l.regenerating = false where l.id = :id")
    int stopRegenerating(UUID id);

    /** Writes the content of a lesson in one statement, so a pass or a link made meanwhile is left alone. */
    @Transactional
    @Modifying
    @Query("update EnglishLesson l set l.topic = :topic, l.explanation = :explanation, l.formula = :formula,"
            + " l.tips = :tips, l.examples = :examples, l.status = 'ready', l.version = l.version + 1 where l.id = :id")
    int writeContent(UUID id, String topic, String explanation, String formula, String tips, String examples);

    /** After a restart nothing is rewriting a lesson. */
    @Transactional
    @Modifying
    @Query("update EnglishLesson l set l.regenerating = false where l.regenerating = true")
    int clearRegenerating();

    boolean existsByTaskIdAndPassedAtIsNull(UUID taskId);

    List<EnglishLesson> findByNoteIdOrderByPosition(UUID noteId);

    List<EnglishLesson> findByStatusAndSessionIdIsNullOrderByCreatedAtAscPositionAsc(String status);

    List<EnglishLesson> findBySessionIdNotNullOrderByCreatedAtAscPositionAsc();

    List<EnglishLesson> findByNoteIdInOrderByPosition(Collection<UUID> noteIds);
}

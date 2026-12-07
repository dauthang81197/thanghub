package com.thanghub.english;

import com.thanghub.core.common.UuidV7;
import com.thanghub.core.study.StudyEvents;
import com.thanghub.core.study.StudyTasks;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Turns ready lessons into review sessions, one task per lesson and one calendar event per session.
 * Three steps, each saved at once, so a run that stops halfway is finished by the next one without duplicates.
 */
@Service
class EnglishScheduler {
    private static final Logger LOG = LoggerFactory.getLogger(EnglishScheduler.class);
    static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    static final LocalTime EVENING = LocalTime.of(22, 0);
    private static final int MAX_TITLE = 300;

    private final EnglishLessonRepository lessons;
    private final EnglishSessionRepository sessions;
    private final StudyTasks tasks;
    private final StudyEvents events;
    private final TransactionTemplate tx;
    private final Clock clock;

    EnglishScheduler(EnglishLessonRepository lessons, EnglishSessionRepository sessions, StudyTasks tasks,
            StudyEvents events, TransactionTemplate tx, Clock clock) {
        this.lessons = lessons;
        this.sessions = sessions;
        this.tasks = tasks;
        this.events = events;
        this.tx = tx;
        this.clock = clock;
    }

    /** Safe to call at any time and any number of times. */
    synchronized void schedule() {
        step("assign", this::assign);
        step("tasks", this::makeTasks);
        step("events", this::makeEvents);
        step("finish", this::finishPassed);
    }

    private static void step(String name, Runnable work) {
        try {
            work.run();
        } catch (RuntimeException e) {
            LOG.warn("English scheduling step {} failed: {}", name, e.getClass().getSimpleName());
        }
    }

    private void assign() {
        tx.executeWithoutResult(s -> {
            List<EnglishLesson> waiting = lessons.findByStatusAndSessionIdIsNullOrderByCreatedAtAscPositionAsc(
                    EnglishLesson.READY);
            if (waiting.isEmpty()) {
                return;
            }
            Instant now = Instant.now(clock);
            LocalDate today = LocalDate.ofInstant(now, ZONE);
            LocalDate start = now.isBefore(startOf(today)) ? today : today.plusDays(1);
            Map<UUID, EnglishSession> byId = new HashMap<>();
            Map<LocalDate, Integer> counts = new java.util.TreeMap<>();
            Map<LocalDate, EnglishSession> byDay = new HashMap<>();
            for (EnglishSession session : sessions.findByDayGreaterThanEqualOrderByDay(start)) {
                byId.put(session.getId(), session);
                byDay.put(session.getDay(), session);
                counts.put(session.getDay(), 0);
            }
            for (EnglishLesson l : lessons.findBySessionIdNotNullOrderByCreatedAtAscPositionAsc()) {
                EnglishSession session = byId.get(l.getSessionId());
                if (session != null) {
                    counts.merge(session.getDay(), 1, Integer::sum);
                }
            }
            int next = 0;
            for (SessionPlanner.Slot slot : SessionPlanner.plan(start, counts, waiting.size())) {
                EnglishSession session = byDay.get(slot.day());
                if (session == null) {
                    session = sessions.saveAndFlush(new EnglishSession(UuidV7.next(), slot.day(), startOf(slot.day()), now));
                }
                for (int i = 0; i < slot.add(); i++) {
                    EnglishLesson l = waiting.get(next++);
                    lessons.assignSession(l.getId(), session.getId());
                }
            }
        });
    }

    private void makeTasks() {
        List<EnglishLesson> all = lessons.findBySessionIdNotNullOrderByCreatedAtAscPositionAsc();
        Map<UUID, EnglishSession> byId = sessions.findAllById(
                all.stream().map(EnglishLesson::getSessionId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(EnglishSession::getId, x -> x));
        for (EnglishLesson l : all) {
            if (l.getTaskId() != null) {
                continue;
            }
            try {
                String title = "Ôn tiếng Anh: " + l.getTopic();
                UUID task = tasks.create(title.length() > MAX_TITLE ? title.substring(0, MAX_TITLE) : title,
                        "Bài ôn: /english?lesson=" + l.getId(), byId.get(l.getSessionId()).getDay());
                lessons.assignTask(l.getId(), task);
            } catch (RuntimeException e) {
                LOG.warn("English review task not created: {}", e.getClass().getSimpleName());
            }
        }
    }

    /** A passed lesson whose task could not be finished at the time (no task yet, no finished status) is finished now. */
    private void finishPassed() {
        for (EnglishLesson l : lessons.findPassedWithOpenTask()) {
            try {
                if (tasks.complete(l.getTaskId())) {
                    lessons.markTaskDone(l.getId(), Instant.now(clock));
                }
            } catch (RuntimeException e) {
                LOG.warn("English review task not finished: {}", e.getClass().getSimpleName());
            }
        }
    }

    private void makeEvents() {
        Instant now = Instant.now(clock);
        Map<UUID, List<EnglishLesson>> bySession = lessons.findBySessionIdNotNullOrderByCreatedAtAscPositionAsc()
                .stream().collect(Collectors.groupingBy(EnglishLesson::getSessionId));
        for (EnglishSession session : sessions.findByDayGreaterThanEqualOrderByDay(LocalDate.ofInstant(now, ZONE))) {
            List<EnglishLesson> inside = bySession.get(session.getId());
            if (inside == null || !session.getStartsAt().isAfter(now)) {
                continue;
            }
            String title = "Ôn tiếng Anh (" + inside.size() + " bài)";
            String note = inside.stream().map(l -> "- " + l.getTopic()).collect(Collectors.joining("\n"));
            try {
                if (session.getEventId() == null
                        || !events.update(session.getEventId(), title, session.getDay(), EVENING, note)) {
                    session.setEventId(events.create(title, session.getDay(), EVENING, note));
                    sessions.save(session);
                }
            } catch (RuntimeException e) {
                LOG.warn("English review event not saved: {}", e.getClass().getSimpleName());
            }
        }
    }

    private static Instant startOf(LocalDate day) {
        return day.atTime(EVENING).atZone(ZONE).toInstant();
    }
}

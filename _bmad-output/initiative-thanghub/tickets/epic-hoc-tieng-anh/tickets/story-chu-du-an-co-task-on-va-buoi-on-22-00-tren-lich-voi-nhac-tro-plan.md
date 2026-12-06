---
title: 'Story 7.2: task ôn và buổi ôn 22:00 trên Lịch với nhắc trong app'
type: feature
ticket: '2'
created: '2026-12-06'
status: built
baseline_revision: '60669ba73b2e9ec6b848733ae8f4b5caaa4b039b'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: []
review_loop_iteration: 0
context:
  - _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md
  - _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Bài ôn của 7.1 mới nằm trong trang Học tiếng Anh; chưa thành task ôn, chưa có buổi trên Lịch và chưa có nhắc.

**Approach:** Khi bài ôn sẵn sàng, mỗi bài thành đúng một task trong module Task, các bài được gom thành buổi 22:00 (giờ Việt Nam, tối đa 5 bài mỗi buổi, chia đều) và mỗi buổi thành một sự kiện trên Lịch nhắc đúng giờ. Module `english` nối với Task và Lịch qua hai cổng (interface) đặt ở `core`, mà Task và Lịch tự cài; `english` không phụ thuộc hai module đó nên luật AD-1 vẫn giữ.

## Boundaries & Constraints

**Always:** `english`, `task`, `calendar` chỉ phụ thuộc `core`; mỗi bài ôn có tối đa một task; xếp lịch chạy lại bao nhiêu lần cũng không tạo task hay sự kiện trùng; bài chưa có nội dung (`pending`) không được xếp; sự kiện buổi ôn không lặp, nhắc đúng giờ, qua cơ chế sự kiện sẵn có của Lịch; bảng tiền tố `eng_`, không khóa ngoại sang bảng của module khác; migration mới là V26; log không ghi nội dung ghi chú.

**Never:** Làm trắc nghiệm, chấm điểm, khóa Done (7.3); flashcard (7.4); email; `english` sửa hay xóa task hoặc sự kiện của người dùng (chỉ đổi tên và ghi chú sự kiện của chính buổi ôn); đổi cách task thường và sự kiện thường hoạt động; để `task` hoặc `calendar` phụ thuộc `english`.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Ba bài, gửi 20:00 | 3 bài sẵn sàng | 3 task (tên theo lỗi, hạn hôm nay, trạng thái đứng đầu), 1 buổi 22:00 hôm nay, 1 sự kiện "Ôn tiếng Anh (3 bài)" nhắc đúng giờ | Không lỗi |
| Mười hai bài | 12 bài | 3 buổi 4+4+4 vào 3 ngày liên tiếp, mỗi buổi một sự kiện | Không lỗi |
| Sau 22:00 | Gửi 22:30 | Buổi đầu 22:00 ngày hôm sau | Không lỗi |
| Buổi còn chỗ | Buổi hôm nay có 3 task; gửi thêm 4 lúc 21:00 | 2 bài vào buổi hôm nay (sự kiện thành 5 bài), 2 bài sang buổi ngày mai | Không lỗi |
| Task hoặc Lịch lỗi | Cổng báo lỗi khi tạo | Bài ôn và ghi chú giữ nguyên, bài hiện "chưa xếp lịch" | "Xếp lịch lại" làm phần thiếu, không trùng |
| Chạy hai lần | Bài đã có task | Vẫn một task, một sự kiện | Không lỗi |
| Xóa tách rời | Xóa sự kiện buổi ôn, hoặc xóa một task ôn | Task còn khi xóa sự kiện; bài ôn còn khi xóa task; thêm bài vào buổi mất sự kiện thì tạo sự kiện mới | Không lỗi |
| Bài chưa sẵn sàng | Bài `pending` | Không task, không buổi | Xếp sau khi bài `ready` |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/com/thanghub/english/EnglishService.java` -- `process` kết thúc bằng gọi xếp lịch; `retry` cũng vậy; không cần đổi luật sinh bài.
- `backend/src/main/java/com/thanghub/english/EnglishController.java` -- `LessonRef` thêm `sessionAt`, `scheduled`; thêm `POST /api/v1/english/schedule`.
- `backend/src/main/java/com/thanghub/task/TaskService.java` -- `create(JsonNode)` nhận `title` và `due {date, time}`; `update(id, patch)` nhận `description`; cài cổng ở `task/StudyTasksAdapter`.
- `backend/src/main/java/com/thanghub/calendar/CalendarService.java` -- `create(Draft)`, `update(id, Draft)` (Draft toàn chữ: title, date, time `HH:mm`, note, lead `"0"`, repeat `"none"`); `locked(id)` ném 404 khi sự kiện đã mất; cài cổng ở `calendar/StudyEventsAdapter`.
- `backend/src/main/java/com/thanghub/core/assistant/AssistantModule.java` -- mẫu cổng ở `core` mà module nghiệp vụ cài; cổng mới ở `core/study`.
- `backend/src/main/resources/db/migration/V25__english_lesson.sql` -- bảng hiện có; V26 thêm `eng_session` và cột `session_id`, `task_id` cho `eng_lesson`.
- `backend/src/test/java/com/thanghub/ArchitectureTest.java` -- luật AD-1, không đổi; phải vẫn xanh.
- `backend/src/test/java/com/thanghub/calendar/*IntegrationTest.java`, `task/*` -- mẫu điều khiển `Clock` và gọi API Task/Lịch trong test.
- `frontend/src/features/english/EnglishPage.tsx`, `api.ts` -- hiện buổi ôn mỗi bài, banner "Xếp lịch lại", mở bài theo `?lesson=`.
- `frontend/src/features/documentation/content.ts` -- cập nhật mục Học tiếng Anh.

## Tasks & Acceptance

**Execution:**
- [x] `backend/.../core/study/StudyTasks.java`, `StudyEvents.java` -- hai cổng public (`create`; `update` trả false khi sự kiện không còn) -- cách `english` dùng Task và Lịch mà không phụ thuộc chúng
- [x] `backend/.../task/StudyTasksAdapter.java`, `calendar/StudyEventsAdapter.java` -- cài cổng trên `TaskService` và `CalendarService` -- Task và Lịch tự giữ luật của mình
- [x] `backend/src/main/resources/db/migration/V26__english_schedule.sql` -- `eng_session(id, day unique, starts_at, event_id, created_at)`, `eng_lesson.session_id`, `eng_lesson.task_id`
- [x] `backend/.../english/SessionPlanner.java` -- hàm thuần chia bài vào buổi: đổ đầy buổi còn chỗ từ ngày bắt đầu, phần còn lại `ceil(r/5)` buổi chia đều trên các ngày chưa có buổi -- luật 4–5 và chia đều
- [x] `backend/.../english/EnglishScheduler.java` -- khóa một lần chạy; xếp bài `ready` chưa có buổi, tạo task còn thiếu, tạo hoặc cập nhật sự kiện từng buổi; lỗi cổng thì ghi log và để dành cho lần sau -- idempotent
- [x] `backend/.../english/EnglishService.java`, `EnglishController.java` -- gọi xếp lịch cuối `process`; `POST /schedule`; `LessonRef` có `sessionAt`, `scheduled`
- [x] `backend/src/test/.../english/SessionPlannerTest.java`, `EnglishScheduleIntegrationTest.java` -- phủ ma trận I/O bằng cổng thật, `Clock` điều khiển được, đọc lại qua API Task và Lịch và bảng nhắc
- [x] `frontend/src/features/english/` -- dòng buổi ôn ở mỗi bài, banner và nút "Xếp lịch lại", `?lesson=` mở bài, test
- [x] `frontend/src/features/documentation/content.ts` -- thêm tính năng, story 7.2, bỏ 7.2 khỏi "Sắp làm"

**Acceptance Criteria:**
- Given 3 bài sẵn sàng lúc 20:00, when xếp lịch, then có 3 task ở module Task, 1 sự kiện 22:00 trên Lịch và nhắc đúng giờ.
- Given Task hoặc Lịch lỗi, when xếp, then bài còn nguyên và "Xếp lịch lại" hoàn tất không trùng.
- Given kiểm kiến trúc, when chạy, then xanh với `task` và `calendar` không biết `english`.

## Implementation Notes

- Cổng ở \`core/study\` (\`StudyTasks\`, \`StudyEvents\`); Task và Lịch cài bằng \`StudyTasksAdapter\`, \`StudyEventsAdapter\`. \`ArchitectureTest\` vẫn xanh, không đổi luật. Quyết định này thuộc câu hỏi mở AD-1 của epic; 7.3 dùng cùng cách.
- Migration V26 (V25 là của 7.1). Worktree khác cũng ở V24: kiểm số khi gộp.
- Làm trực tiếp, không dùng subagent (chưa được phép).
- Tạo task là hai lời gọi (tạo, rồi ghi mô tả) vì \`TaskService.create\` chỉ nhận tên và hạn; ghi mô tả lỗi thì task vẫn giữ, chỉ thiếu dòng "Bài ôn: …".
- Nếu tiến trình chết đúng giữa lúc tạo task và lưu \`task_id\`, lần xếp sau tạo thêm một task cho bài đó. Chấp nhận (một người dùng, xác suất rất nhỏ).
- Kiểm tra: backend 407 test xanh (SessionPlanner 4, EnglishScheduleIntegration 7, EnglishLessonIntegration 9, Architecture 6); frontend 269 test, \`tsc\`, \`vite build\` sạch.

## Plan Change Log

## Review Triage Log

Không có lens độc lập (chưa được dùng subagent); người build tự rà diff. \`lenses_ran\` để trống vì lý do đó.

| Verdict | Chỗ xem | Bằng chứng |
|---|---|---|
| low | \`StudyTasksAdapter\`: ghi mô tả lỗi sau khi tạo task | đã sửa: lỗi mô tả được nuốt và ghi log để không mất id task, tránh task trùng |
| low | \`EnglishScheduler.makeTasks\`: chết giữa tạo task và lưu \`task_id\` | hiếm, một người dùng; ghi ở Implementation Notes, không thêm cơ chế |
| false | \`EnglishService.write\` ghi đè \`session_id\` bằng bản cũ | chỉ bài \`pending\` được ghi, và bài chỉ được xếp sau khi \`ready\` |
| false | Khớp bảng I/O | 8 hàng đều có test chạy xanh (7 tích hợp + planner) |

## Design Notes

- **Quyết định AD-1 (câu hỏi mở của epic):** cổng ở `core/study`, Task và Lịch cài, `english` gọi. Ngược hướng (`english` gọi thẳng `TaskService`) làm hỏng ArchUnit. 7.3 dùng cùng cách: `core` có một cổng để Task hỏi "task này có bị khóa xong không", `english` cài.
- **Liên kết lỏng:** `eng_lesson.task_id` và `eng_session.event_id` không có khóa ngoại; xóa task hay sự kiện không đụng bài ôn. Sự kiện mất thì lần xếp sau tạo sự kiện mới cho buổi đó.
- **Task trỏ về bài:** mô tả task ghi "Bài ôn: /english?lesson=<id>"; Task hiển thị mô tả là chữ thường nên đây là đường dẫn để mở, không phải liên kết bấm được.
- **Thứ tự mỗi lần xếp:** (A) gán buổi cho bài `ready` chưa có buổi, (B) tạo task cho bài chưa có task, (C) tạo hoặc cập nhật sự kiện từng buổi. Mỗi bước lưu ngay; lần sau tiếp tục từ chỗ dở.
- **Ngày bắt đầu:** hôm nay nếu bây giờ trước 22:00, ngược lại ngày mai (giờ Asia/Ho_Chi_Minh).

## Verification

**Commands:**
- `mvn -q -f backend/pom.xml test -Dtest='SessionPlannerTest,EnglishScheduleIntegrationTest,EnglishLessonIntegrationTest,ArchitectureTest'` -- expected: BUILD SUCCESS (cần Docker)
- `npm --prefix frontend test -- --run` -- expected: mọi test xanh
- `npm --prefix frontend run build` -- expected: không lỗi kiểu

**Manual checks (if no CLI):**
- Gửi ba lỗi, xem Lịch có buổi 22:00 và Task có ba task; tắt module Lịch giả (lỗi) rồi bấm "Xếp lịch lại".

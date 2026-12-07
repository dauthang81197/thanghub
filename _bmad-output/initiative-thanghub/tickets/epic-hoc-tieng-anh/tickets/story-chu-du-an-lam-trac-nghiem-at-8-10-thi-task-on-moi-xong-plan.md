---
title: 'Story 7.3: làm trắc nghiệm, đạt 8/10 thì task ôn mới xong'
type: feature
ticket: '3'
created: '2026-12-06'
status: built
baseline_revision: '88a78ffbcc241eabb8921956ea4ef2b2b520897b'
route: full
route_source: auto
risk: high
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

**Problem:** Task ôn (7.2) đổi sang xong được bằng tay, và bài ôn chưa có phần làm bài, chấm điểm.

**Approach:** Chủ dự án làm 10 câu trong hộp bài ôn rồi nộp; server chấm bằng đáp án đã lưu, ghi điểm từng lần nộp. Đạt từ 80% (8/10) thì bài ôn thành "đã đạt" và task của nó tự sang trạng thái xong. Cho đến lúc đạt, module Task từ chối mọi lần đổi task ôn sang một trạng thái có cờ xong, từ bảng, board, trợ lý chat hay API. Task hỏi qua cổng `StudyLocks` đặt ở `core/study`, `english` cài; Task không biết `english`. Đáp án và giải thích chỉ trả về sau khi nộp.

## Boundaries & Constraints

**Always:** khóa theo cờ `done` của trạng thái, không theo tên; khóa chỉ áp cho task gắn với bài ôn chưa đạt, sau khi đạt thì task đổi tay thoải mái; mọi đường đổi trạng thái đều qua `TaskService.update` nên khóa đặt ở đó; chấm trên server, client chỉ gửi số thứ tự lựa chọn; mỗi lần nộp một dòng `eng_attempt` (điểm, tổng, đạt hay chưa, câu trả lời, giờ); chỉ lần đạt đầu tiên mới đưa task sang xong; `english`, `task`, `calendar` chỉ phụ thuộc `core`; migration V27; log không ghi nội dung câu trả lời.

**Never:** Flashcard (7.4); lặp giãn cách, nút "đã nhớ"; hạn chế số lần làm lại; khóa task thường hay đổi cách task thường hoạt động; trả `correctIndex` hay giải thích trong `GET /lessons/{id}` (đáp án chỉ ra sau khi nộp); để `task` phụ thuộc `english`.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Đạt | Nộp 10 câu đúng 8 | Lần nộp lưu 8/10 đạt; bài ôn đã đạt; task sang trạng thái xong | Không lỗi |
| Chưa đạt | Nộp đúng 7 | Lưu 7/10 chưa đạt; trả đáp án đúng và giải thích; task không đổi | Không lỗi; làm lại được |
| Làm lại đạt | Sau 7/10 nộp 9/10 | Hai dòng điểm; bài đạt; task xong | Không lỗi |
| Khóa Done | Task ôn chưa đạt, đổi sang trạng thái có cờ xong qua API (bảng, board dùng cùng API) hoặc trợ lý | Từ chối, lỗi nêu phải đạt 8/10 | 400, field `status` |
| Đổi sang trạng thái khác | Cùng task, đổi sang trạng thái không có cờ xong | Cho phép | Không lỗi |
| Task thường | Task không gắn bài ôn | Đổi xong như cũ | Không lỗi |
| Sau khi đạt | Bài đã đạt, đổi task tay | Cho phép (kể cả mở lại) | Không lỗi |
| Nộp sai dạng | Thiếu câu, lựa chọn ngoài 0–3, bài chưa có nội dung | Không lưu lần nộp | 400 field `answers`, 404 bài không có |
| Lộ đáp án | `GET /lessons/{id}` | Câu hỏi và lựa chọn, không `correctIndex` không giải thích | Không lỗi |
| Task chưa có hay đã mất | Bài đạt mà `task_id` null hoặc task đã xóa | Vẫn lưu đạt; không lỗi; task được tạo sau đó thì tạo ở trạng thái xong | Không lỗi |

</frozen-after-approval>

## Code Map

- `backend/.../core/study/StudyLocks.java` (mới) -- `boolean locksDone(UUID taskId)`; `StudyTasks` thêm `void complete(UUID taskId)` (đưa task sang trạng thái xong đứng đầu theo thứ tự, bỏ qua khóa).
- `backend/.../task/TaskService.java:108` -- trong nhánh `status` của `update`: nếu trạng thái mới có `isDone()`, khác trạng thái hiện tại và `locks.locksDone(id)` thì `ApiProblem.badRequest("status", …)`. Thêm `complete(UUID)` package-private không qua khóa; `StudyTasksAdapter` gọi.
- `backend/.../english/EnglishLocks.java` (mới) -- cài `StudyLocks`: có bài với `task_id` này và `passed_at` rỗng.
- `backend/.../english/EnglishLesson.java`, repository -- cột `passed_at`; `existsByTaskIdAndPassedAtIsNull`.
- `backend/.../english/EnglishAttempt*.java` (mới), `V27__english_quiz.sql` -- bảng `eng_attempt(id, lesson_id fk cascade, score, total, passed, answers text, created_at)`; `eng_lesson.passed_at`.
- `backend/.../english/QuizService.java` (mới) -- `submit(lessonId, List<Integer>)`: kiểm dạng, chấm, lưu, đạt lần đầu thì ghi `passed_at` rồi `tasks.complete`; lỗi hoàn thành task chỉ ghi log.
- `backend/.../english/EnglishScheduler.java` (makeTasks) -- bài đã đạt mà mới có task thì gọi `complete` sau khi tạo.
- `backend/.../english/EnglishController.java` -- `GET /lessons/{id}` bỏ `correctIndex`, giải thích; thêm `passed`, `bestScore`, `attempts`; `POST /lessons/{id}/attempts` → `{score,total,passed,results[{questionId,chosen,correctIndex,explanation}]}`; `LessonRef` thêm `passed`, `bestScore`.
- `backend/src/test/.../english/EnglishQuizIntegrationTest.java` (mới), `task/*` tests mẫu; `EnglishLessonIntegrationTest` sửa chỗ đang đọc đáp án ở GET.
- `frontend/src/features/english/components/LessonDialog.tsx`, `api.ts`, `EnglishPage.tsx` -- chọn đáp án từng câu, nút "Nộp bài", kết quả điểm và đáp án sau khi nộp, "Làm lại"; dòng bài ôn hiện "đã đạt 9/10".
- `frontend/src/features/documentation/content.ts` -- thêm tính năng, story 7.3; sửa 7.1 bỏ câu "xem đáp án" ở phần mô tả.

## Tasks & Acceptance

**Execution:**
- [x] `core/study/StudyLocks.java`, `StudyTasks.complete`, `TaskService` khóa và `complete`, `EnglishLocks`
- [x] `V27__english_quiz.sql`, entity và repository điểm, `QuizService`, controller
- [x] `EnglishScheduler` hoàn thành task cho bài đã đạt
- [x] `EnglishQuizIntegrationTest` phủ ma trận qua API thật (task, trợ lý chat nếu có thể gọi đơn giản, trạng thái có cờ xong); sửa `EnglishLessonIntegrationTest`
- [x] Frontend làm bài, kết quả, test
- [x] `documentation/content.ts`

**Acceptance Criteria:**
- Given nộp 7/10, then task chưa xong và hiện đáp án đúng kèm giải thích; làm lại đạt 8/10 thì task xong.
- Given task ôn chưa đạt, when đổi sang xong từ API (bảng, board dùng API này) hay trợ lý, then bị từ chối; task thường vẫn đổi được.
- Given các lần nộp, then điểm mỗi lần còn trong database.
- Given kiểm kiến trúc, then xanh.

## Implementation Notes

- Khóa nằm một chỗ ở `TaskService.update`; cổng `StudyLocks` (english cài) và `StudyTasks.complete` ở `core/study`. `ArchitectureTest` xanh.
- Migration V27. Làm trực tiếp, không dùng subagent (chưa được phép).
- `GET /lessons/{id}` không còn `correctIndex` và giải thích, nên test 7.1 và mô tả tài liệu 7.1 đã sửa theo.
- Trợ lý chat: không có test riêng cho đường chat; đã đọc `ChatService` thấy `ErrorResponseException` từ `TaskService.update` được bắt và báo lại lý do, cùng một chỗ chặn như API.
- Kiểm tra: backend 415 test xanh (thêm EnglishQuizIntegration 8); frontend 271 test, `tsc`, `vite build` sạch.

## Plan Change Log

## Review Triage Log

Không có lens độc lập (chưa được dùng subagent); người build tự rà diff, `lenses_ran` để trống vì lý do đó.

| Verdict | Chỗ xem | Bằng chứng |
|---|---|---|
| low | Hai lần nộp đạt cùng lúc có thể cùng thấy `passed_at` rỗng | một người dùng; hậu quả chỉ là gọi `complete` hai lần, idempotent |
| false | Task thường bị khóa nhầm | `locksDone` chỉ đúng khi có bài với `task_id` này chưa đạt; test `anOrdinaryTaskStillGoesToDone` |
| false | Mở khóa bằng cách bật cờ xong cho trạng thái khác | khóa theo cờ lúc đổi, nên trạng thái mới có cờ cũng bị chặn |
| false | Khớp bảng I/O | 10 hàng đều có test xanh (chat: bằng đọc code, xem Implementation Notes) |

## Design Notes

- **Một cửa chặn:** bảng, board và trợ lý đều gọi `TaskService.update` (xác minh ở `TaskAssistant` dòng 260, 288), nên không phải chặn riêng từng màn. Màn có thể vẫn hiện lỗi 400 theo cách chung của app.
- **Khóa chỉ một chiều:** chặn sang trạng thái có cờ xong, không chặn rời khỏi nó. Không có cách làm task ôn chưa đạt thành xong, nhưng bật cờ xong cho trạng thái khác không mở khóa.
- **Cổng đảo hướng so với 7.2:** 7.2 Task cài cổng cho english gọi; 7.3 english cài cổng cho Task gọi. Cả hai trong `core/study`.
- **Ngưỡng:** đạt khi điểm * 100 >= tổng * 80 (8/10).
- **Đáp án lộ:** mỗi lần nộp trả đáp án đúng của cả 10 câu, kể cả khi đạt; chủ dự án một người nên chấp nhận nộp để dò đáp án.
- **Trạng thái xong:** chọn trạng thái có cờ `done` đứng đầu theo thứ tự cột; không có thì ghi log, task giữ nguyên (chủ dự án đổi tay được vì bài đã đạt).

## Verification

**Commands:**
- `mvn -q -f backend/pom.xml test` -- expected: BUILD SUCCESS (cần Docker)
- `npm --prefix frontend test -- --run`, `npm --prefix frontend run build` -- expected: xanh

**Manual checks (if no CLI):**
- Làm bài sai nhiều, thử đặt task ôn sang Done ở bảng và board; làm đạt 8/10 rồi xem task tự xong.

---
epic: epic-hoc-tieng-anh
date: 2026-12-07
verdict: accepted-with-open-items
criteria: declared
headless: false
---

# Retrospective: Học tiếng Anh

## Epic summary

Cả bốn story đã build và commit trên nhánh `feat/english-lessons` (chưa push, chưa gộp vào `main`). Trạng thái trong cây ticket đều là `built`, `state` là `review`; không ticket nào chưa xong (`pending_tickets` rỗng). Không ai đã chuyển `done`: đóng epic là việc của Sofia, do chủ dự án xác nhận.

| Story | Rủi ro | Trạng thái | Phạm vi commit |
|---|---|---|---|
| 7.1 ghi lỗi và bài ôn do AI sinh | medium | built | `b46bb7c..60669ba` (ghi nhận trong plan) |
| 7.2 task ôn, buổi 22:00 trên Lịch | medium | built | `60669ba..88a78ff` |
| 7.3 trắc nghiệm 8/10, khóa Done | high | built | `88a78ff..3989f79` |
| 7.4 từ vựng và flashcard | low | built | `3989f79..b11b7ff` |

Cả bốn đều có `baseline_revision` nằm trong lịch sử nhánh, nên không cần khôi phục. Toàn epic: `b46bb7c..b11b7ff`, 4 commit, 67 file, không merge. Kết quả `git_evidence.py` đã chạy cho cả khoảng.

**Bằng chứng có:** epic file, bốn story file, bốn plan (Implementation Notes, Review Triage Log), PRD epic, diff và commit. **Không có:** nhật ký phiên (ngoài hội thoại này), retrospective trước (đây là epic có retro đầu tiên), run folder khác ngoài PRD epic.

## Findings

Mỗi phát hiện có nguồn. "Fix now" nghĩa là nên sửa trước khi gộp; "defer" là ghi lại để làm sau; "accept" là chấp nhận.

### Aggregate views

| # | Phát hiện | Nguồn | Xử lý |
|---|---|---|---|
| F1 | **Kiến trúc: AD-1 được giữ.** Cổng `StudyTasks`, `StudyEvents`, `StudyLocks` ở `core/study`; `task` và `calendar` cài, `english` gọi hoặc cài. `ArchitectureTest` có thêm `englishIsIsolated` và vẫn xanh. Câu hỏi mở của epic đã được chốt, ghi trong plan 7.2 Design Notes. | `backend/src/main/java/com/thanghub/core/study/`, `ArchitectureTest.java`, plan 7.2, plan 7.3 | Accept |
| F2 | **Lặp: hai đường xử lý nền giống nhau.** `EnglishNote`/`VocabNote`, `EnglishService.process`/`VocabService.process`, hai repository `failProcessing` có cùng hình dạng (lưu trước, chạy nền, `processing`→`done/failed/empty`, thử lại). Cố ý: plan 7.4 Design Notes chọn hai bảng thay vì dùng chung. Ba lần lặp mới đáng gộp. | `EnglishService.java`, `VocabService.java`, plan 7.4 Design Notes | Accept |
| F3 | **Lặp trong test: hàm `accessToken()` đăng nhập chép vào mỗi lớp test tích hợp.** Có 18 lớp test mang bản chép này, trong đó bốn lớp của epic này (`EnglishLessonIntegrationTest`, `EnglishScheduleIntegrationTest`, `EnglishQuizIntegrationTest`, `EnglishVocabIntegrationTest`). Mẫu có từ trước epic, nên không phải lỗi của epic. | `backend/src/test/java/com/thanghub/*/*.java` (`grep -c "private String accessToken"`) | Defer (một lớp trợ giúp test dùng chung, ngoài phạm vi epic) |
| F4 | **Quét toàn bảng ở mỗi lần xếp lịch.** `EnglishScheduler` đọc mọi bài đã có buổi (`findBySessionIdNotNullOrderBy…`) ở ba chỗ, và `schedule()` chạy sau mỗi lần xử lý ghi chú. `EnglishService.list()` đọc mọi ghi chú, mọi buổi (`sessions.findAll()`), mọi lần nộp, không phân trang. Với một người dùng, vài trăm bài, chưa gây hại; tăng theo thời gian. | `EnglishScheduler.java:82,104,129`, `EnglishService.java:94,98` | Defer (khi danh sách bài ôn dài hoặc trang chậm) |
| F5 | **Quy ước cột "xong" lệch với lúc tạo task.** `TaskService.create` luôn lấy trạng thái đứng đầu (`getFirst()`) dù nó có cờ xong. Nếu chủ dự án đặt một trạng thái có cờ xong lên đầu danh sách, mọi task ôn mới sinh ra đã xong và khóa của 7.3 không chặn được, vì khóa chỉ kiểm lúc đổi trạng thái. Chỉ xảy ra khi cấu hình trạng thái bất thường. | `backend/src/main/java/com/thanghub/task/TaskService.java:89`, `QuizService.java` (khóa chỉ ở `update`) | Defer; nếu sửa, `StudyTasks.create` nên chọn trạng thái đầu tiên không có cờ xong |
| F6 | **Spec lệch plan đóng băng.** Plan 7.1 ghi migration "V10" ở khối đóng băng và task dòng 64; thực tế V25. Đã ghi đính chính trong Implementation Notes, nhưng khối đóng băng không sửa được. Nguyên nhân: sắp xếp tên file theo chữ thay vì số. Plan 7.2–7.4 ghi đúng V26–V28 sau khi kiểm bằng `sort -V`. | plan 7.1 dòng 30, 64, 81; commit `60669ba` | Accept; bài học xử lý ở phần Action items |

### Diff-scope review (không dùng subagent)

`bmad-review` cần subagent để chạy các lens song song, mà chủ dự án chưa cho phép. Phần này chạy inline, **phạm vi thu hẹp**: mình tự đọc các điểm biên giữa ticket, không có ai khác review. Mọi story trong epic cũng chỉ được tự rà (quick), không có lens độc lập; bản ghi nằm trong Review Triage Log của từng plan.

| # | Phát hiện | Nguồn | Xử lý |
|---|---|---|---|
| F7 | **Biên 7.2/7.3: task chết giữa lúc tạo và lưu `task_id`.** Nếu tiến trình chết đúng giữa `tasks.create` và `lessons.save`, lần xếp sau tạo thêm một task cho bài đó. Đã ghi nhận ở plan 7.2, đánh giá hiếm. | `EnglishScheduler.java` (`makeTasks`), plan 7.2 Implementation Notes | Accept |
| F8 | **Biên 7.3: hai lần nộp đạt cùng lúc.** `QuizService` đọc `passed_at` rồi ghi; hai lần nộp song song có thể cùng thấy rỗng. Hậu quả duy nhất là `complete` chạy hai lần, vô hại. | `QuizService.java:80-81` | Accept |
| F9 | **Biên 7.1/7.3: đáp án.** 7.1 trả đáp án ở `GET /lessons/{id}`; 7.3 đổi thành chỉ trả sau khi nộp và sửa test cùng tài liệu. Đã ghi chú vào ticket 7.3 từ lúc build 7.1. Đã khớp. | commit `3989f79`, `EnglishLessonIntegrationTest.java` | Accept |
| F10 | **Chat và khóa Done: chưa có test.** Khóa đặt ở `TaskService.update`, chat gọi hàm đó (`TaskAssistant` dòng 260 và 288) và `ChatService` bắt `ErrorResponseException`. Đúng theo đọc code, nhưng không có test chạy đường chat. Tiêu chí "Done when" của epic nêu rõ chat. | plan 7.3 Implementation Notes, `ChatService.java:208-211` | Fix now (một test chat nhỏ, hoặc chủ dự án thử tay một lần) |

## Behavior verification

- **Đã làm:** chạy toàn bộ bộ test: backend 424 test (Postgres thật qua Testcontainers), frontend 278 test, `tsc`, `vite build`. Các test tích hợp gọi API thật, đọc bảng Task, Lịch và nhắc để kiểm hiệu ứng liên module.
- **Chưa làm:** chạy ứng dụng thật với khóa Anthropic thật. Mọi test dùng `TextGenerator` giả, nên chất lượng bài ôn, 10 câu hỏi và thẻ từ vựng do model thật sinh ra chưa được quan sát. Cũng chưa quan sát nhắc trong app đến đúng giờ ±1 phút (OKR-3); test chỉ kiểm có dòng nhắc với đúng nguồn.
- Kết luận: hành vi nghiệp vụ và liên module đã được kiểm bằng test; hành vi với model thật và giờ thật thì **chưa kiểm**.

## Previous-retro follow-through

Không có retrospective trước để theo dõi: đây là retro của epic đầu tiên có file này trong cây (không có file `*-retrospective.md` của epic anh em).

## Action items

| # | Việc | Chủ | Loại |
|---|---|---|---|
| A1 | Thử luồng thật một vòng với khóa AI thật: gửi lỗi, xem Lịch và Task, làm bài đạt 8/10, gửi từ vựng; xem chất lượng nội dung | Chủ dự án | Kiểm tra tay (F10, Behavior) |
| A2 | Thêm một test chat đổi task ôn chưa đạt sang Done và kỳ vọng bị từ chối (hoặc thử tay: nhờ chat đổi trạng thái) | Dev (story nhỏ) | Remediation đề xuất (F10) |
| A3 | Kiểm số migration trước khi gộp: nhánh này V25–V28; `main` và `thanghub-chatui` đang ở V24, nên hiện chưa va chạm, nhưng phiên khác có thể lấy V25 trước | Chủ dự án khi gộp | Quy trình |
| A4 | Khi chọn trạng thái đầu cho task ôn: `StudyTasks.create` bỏ qua trạng thái có cờ xong (F5) | Dev | Remediation đề xuất, defer |
| A5 | Gộp hàm đăng nhập test dùng chung cho 18 lớp test (F3) | Dev | Defer, ngoài epic |
| A6 | Khi chủ dự án cho phép subagent: chạy `bmad-review` độc lập lên khoảng `b46bb7c..b11b7ff` trước khi gộp, vì cả epic chỉ được tự rà | Chủ dự án quyết | Quy trình |
| A7 | Tạo story ảnh flashcard lên R2 khi chủ dự án muốn làm (đã Parked) | Sofia, theo yêu cầu | Backlog (R7) |
| A8 | Cập nhật trạng thái bốn story sang `done` và đóng epic sau khi A1 và gộp xong | Sofia với xác nhận của chủ dự án | Quy trình |

**Bài học về quy trình (ngăn lần sau):** (1) Số migration kiểm bằng `sort -V` hoặc đếm số, không dùng `ls | tail`; đã làm ở 7.2–7.4, nên ghi thành quy ước nếu chưa. (2) Plan có checkpoint (7.2, 7.3) giúp chốt câu hỏi AD-1 sớm và đã tránh làm lại. (3) Story rủi ro cao (7.3) nên có review độc lập, hiện chưa có.

## Decision records

Các quyết định thỏa phép thử (khó đảo ngược, bất ngờ nếu thiếu ngữ cảnh, đã cân nhắc đánh đổi, chưa có ADR trong repo):

1. **Cổng ở `core/study` thay vì cho `english` gọi thẳng `task` và `calendar`.** Plan 7.2 và 7.3 Design Notes; commit `88a78ff` và `3989f79`. Lý do trong plan: luật AD-1 do ArchUnit kiểm; gọi ngược hướng làm hỏng kiểm tra. Đề xuất ghi thành ADR `adr-english-study-ports-in-core.md`.
2. **Khóa Done đặt ở `TaskService.update` (một cửa) theo cờ `done` của trạng thái, không theo tên.** Plan 7.3 Design Notes; commit `3989f79`. Đề xuất ADR `adr-review-task-done-lock-in-task-service.md`.

Chủ dự án duyệt cả hai ngày 2026-12-07; đã viết `docs/decisions/adr-english-study-ports-in-core.md` và `docs/decisions/adr-review-task-done-lock-in-task-service.md` (commit `0ba42a5`).

## Acceptance verdict

**Accepted-with-open-items**, tiêu chí **declared** (epic file có Requirements R1–R9 và Done when).

| Tiêu chí "Done when" | Bằng chứng |
|---|---|
| Gửi đoạn có vài lỗi: có bài ôn, mỗi lỗi một task, buổi 22:00 trên Lịch, nhắc trong app | `EnglishLessonIntegrationTest` (9), `EnglishScheduleIntegrationTest` (7): 3 task, 1 sự kiện 22:00, 1 dòng nhắc |
| Task ôn chỉ xong khi đạt 8/10; bảng, board, chat, API đều từ chối | `EnglishQuizIntegrationTest` (8): API bị chặn 400 `status`, task thường vẫn đổi được; bảng và board dùng chung API; chat chỉ xác minh bằng đọc code (F10) |
| Từ vựng thành flashcard, không sinh task | `EnglishVocabIntegrationTest` (9): số task và sự kiện không đổi |
| Số ngày có ghi nhận đọc được; nhắc đúng giờ ±1 phút | Ngày: truy vấn SQL theo giờ Việt Nam có trong test 7.4; nhắc ±1 phút dùng hạ tầng Lịch sẵn, chưa quan sát với giờ thật |

Các mục còn mở không làm trượt tiêu chí nhưng nên xử lý trước khi gộp: A1 (chạy thật), A2 (đường chat), A6 (review độc lập). Không có finding chặn. Mọi ticket đã `built`, không có ticket chưa xong. Phán quyết của người có thể ghi đè phán quyết máy.

## Open questions

1. Chủ dự án có muốn một lượt review độc lập (subagent) cho cả epic trước khi gộp không? Câu trả lời đổi phán quyết nếu review thấy lỗi chặn.
2. (Đã trả lời: hai ADR được duyệt và ghi.)

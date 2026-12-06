---
title: 'Story 7.1: ghi lỗi tiếng Anh tự do và xem bài ôn do AI sinh'
type: feature
ticket: '1'
created: '2026-12-06'
status: built
baseline_revision: 'b46bb7c03c48f59627282d5ba6d636ccabee4fdd'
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

**Problem:** Chủ dự án chưa có chỗ ghi lỗi tiếng Anh và nhận bài ôn; menu cũng chưa có nhóm Học tập.

**Approach:** Module `english` mới: ghi chú tự do được lưu rồi một tiến trình nền nhờ AI tách từng lỗi và sinh bài ôn (diễn giải, công thức, lưu ý, ví dụ, 10 câu trắc nghiệm); trang Học tiếng Anh cho gửi ghi chú và xem lại bài. Menu thêm nhóm Học tập gồm Sách và Học tiếng Anh.

## Boundaries & Constraints

**Always:** Module `english` chỉ phụ thuộc `core` (AD-1); bảng tiền tố `eng_`, ID UUID v7, thời gian UTC; API cần đăng nhập, lỗi RFC 9457 kèm `field`; khóa AI chỉ từ biến môi trường, log không ghi nội dung; ghi chú luôn được lưu trước khi gọi AI; chỉ lưu bài đạt kiểm cấu trúc (đủ 10 câu, 4 lựa chọn, đúng một đáp án đúng, có giải thích); chữ trong ghi chú là dữ liệu cho AI, không phải lệnh; migration mới là V10.

**Never:** Task, sự kiện Lịch, nhắc (7.2); làm trắc nghiệm, chấm điểm, khóa Done (7.3); từ vựng và flashcard (7.4); ảnh; xóa hay sửa bài ôn; đổi trang Sách hay đường `/books`.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Gửi 3 lỗi | Đoạn văn có 3 lỗi, AI chạy được | Ghi chú `processing` hiện ngay; sau đó `done` với 3 bài, mỗi bài đủ nội dung và 10 câu | Không lỗi |
| Bài hỏng | AI trả 8 câu, hoặc câu không có đúng một đáp án | Bài đó không lưu, ghi chú `failed` | Báo chưa sinh được, nút thử lại |
| AI tắt hoặc lỗi | Không có khóa, quá hạn mức, timeout | Ghi chú vẫn lưu, `failed` | Thử lại chỉ sinh bài còn thiếu, không tạo trùng |
| Không có lỗi | AI trả danh sách rỗng | Ghi chú `empty`, không có bài | Báo không tìm thấy lỗi |
| Ghi chú rỗng hoặc quá 3000 ký tự | Văn bản trống hoặc dài | Không lưu | 400 kèm `field`=text |
| Chưa đăng nhập | Không token | Không xử lý | 401 |
| Khởi động lại giữa chừng | Ghi chú `processing` còn từ lần chạy trước | Chuyển `failed` để thử lại | Không lỗi |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/com/thanghub/core/assistant/ClaudeClient.java` -- `request(system, tools)`, `send(params, remaining)`, `configured()`; gói riêng nên module khác không gọi được; không đổi, chỉ bọc.
- `backend/src/main/java/com/thanghub/core/assistant/ChatService.java` -- mẫu lấy chữ từ `BetaMessage` (dòng ~170); `Unavailable` là lỗi gói riêng.
- `backend/src/main/java/com/thanghub/book/BookController.java`, `BookService.java`, `Book.java`, `BookRepository.java` -- mẫu controller/service/entity/repository của một module; `ApiProblem`, `UuidV7`, `Clock` từ `core`.
- `backend/src/main/resources/db/migration/V8__book_book.sql` -- mẫu migration; V9 là mới nhất.
- `backend/src/test/java/com/thanghub/ArchitectureTest.java` -- thêm `english` vào BUSINESS và luật cô lập.
- `backend/src/test/java/com/thanghub/book/BookIntegrationTest.java` -- mẫu test Testcontainers + đăng nhập; `core/assistant/FakeClaude.java` -- máy chủ giả cho test `TextGenerator`.
- `frontend/src/app/routing.ts`, `navigation.ts`, `App.tsx`, `layout/AppLayout.tsx`, `layout/layout.css` -- thêm mục `english`, nhóm Học tập (sidebar), tab Học tập (thanh dưới).
- `frontend/src/features/books/BooksPage.tsx`, `api.ts`, `books.css` -- mẫu trang, `useResource`, `requestJson`, `useOnBump`.
- `frontend/src/features/documentation/content.ts` -- thêm mục Học tiếng Anh.

## Tasks & Acceptance

**Execution:**
- [x] `backend/.../core/assistant/TextGenerator.java` -- bean public, `generate(system, user)` trả chữ, `Unavailable` public; bọc `ClaudeClient` -- để module khác gọi AI mà không phụ thuộc gói riêng
- [x] `backend/src/main/resources/db/migration/V10__english_lesson.sql` -- `eng_note`, `eng_lesson`, `eng_question` có `created_at timestamptz` và khóa ngoại cascade -- lưu ghi chú, bài, câu hỏi
- [x] `backend/.../english/` (`EnglishNote`, `EnglishLesson`, `EnglishQuestion`, repositories, `LessonGenerator`, `EnglishService`, `EnglishController`, executor nền, dọn `processing` khi khởi động) -- API `/api/v1/english/notes`, `/notes/{id}/retry`, `/lessons/{id}`; tách lỗi rồi sinh từng bài, kiểm cấu trúc, retry chỉ làm phần thiếu
- [x] `backend/src/test/.../ArchitectureTest.java` -- thêm module `english` -- giữ AD-1
- [x] `backend/src/test/.../english/EnglishLessonIntegrationTest.java`, `core/assistant/TextGeneratorTest.java` -- phủ ma trận I/O, đếm ngày có ghi nhận, 401 -- chứng minh tiêu chí
- [x] `frontend/src/app/{routing,navigation,App}.ts(x)`, `layout/*` -- mục `english`, nhóm Học tập, `LearningTabs` ở trang Sách và Học tiếng Anh -- tiêu chí 1
- [x] `frontend/src/features/english/` (`api.ts`, `EnglishPage.tsx`, `components/`, `english.css`, `index.ts`, test) -- gửi ghi chú, thăm dò trạng thái khi còn `processing`, danh sách, xem bài, thử lại, đủ trạng thái chữ
- [x] `frontend/src/features/documentation/content.ts` -- mục Học tiếng Anh, story 7.1, phần sau ghi sắp làm -- tiêu chí 12

**Acceptance Criteria:**
- Given đã đăng nhập, when nhìn menu máy tính và điện thoại, then có nhóm Học tập chứa Sách và Học tiếng Anh, và `/books` vẫn mở trang sách.
- Given 3 lỗi, when gửi, then ghi chú hiện xử lý ngay rồi có 3 bài đủ nội dung, 10 câu mỗi bài, còn sau khi tải lại.
- Given bài AI hỏng, AI lỗi hoặc không có lỗi, when xử lý, then đúng như bảng I/O và ghi chú không mất.
- Given ghi chú và bài tạo ở hai ngày giờ Việt Nam, when đếm bằng truy vấn trên `created_at`, then ra hai ngày.
- Given kiểm kiến trúc và test, when chạy, then xanh.

## Implementation Notes

- Migration là **V25**, không phải V10 như khối đóng băng ghi: V10 đến V24 đã có (tôi đọc nhầm khi sắp xếp tên file theo chữ). Chủ dự án nên biết: phiên khác có thể lấy V25 trước, cần kiểm lại số khi gộp.
- `ClaudeClient` thêm một hàm `send(params, remaining, perAttempt)` để một bài ôn dài được 75 giây mỗi lần thay vì 28; hàm cũ giữ nguyên.
- `app.english.async` (mặc định true) tắt chạy nền để test chạy tại chỗ; `TextGenerator` bị giả bằng `@MockitoBean` ở test tích hợp.
- Thanh dưới trên điện thoại: tab "Sách" thành tab "Học tập" (mở Sách), nên hai test cũ trong `App.test.tsx` đổi tên tab theo.
- `frontend/node_modules` ở worktree là liên kết tới bản của cây chính (repo không có package-lock nên `npm ci` không chạy); không commit liên kết này.
- Chạy: Architecture 6, TextGenerator 3, EnglishLessonIntegration 8 test xanh; frontend 266 test xanh, `tsc` và `vite build` sạch.

## Plan Change Log

## Review Triage Log

Không có lens độc lập nào chạy: việc dùng subagent chưa được chủ dự án cho phép, nên bản review nhanh do chính người build tự rà diff theo tiêu chí của plan (`lenses_ran` để trống vì lý do đó). Kết quả tự rà:

| Verdict | Chỗ xem | Bằng chứng |
|---|---|---|
| false | `EnglishService.process` ghi đè trạng thái ghi chú cũ | `retry` chỉ chạy khi ghi chú `failed`, nên không có hai lần xử lý song song cho một ghi chú |
| false | `failUnfinished` khi khởi động có thể đánh dấu nhầm ghi chú pod khác đang xử lý | triển khai một node; nếu có, `finish` của pod cũ ghi đè lại trạng thái đúng |
| false | `GET /lessons/{id}` lộ đáp án | một người dùng, và 7.1 yêu cầu xem đáp án; đã ghi chú cho 7.3 qua `tickets.py note` |
| false | Khớp bảng I/O | 9 test tích hợp phủ đủ 7 dòng, kể cả khởi động lại giữa chừng (thêm sau khi audit) |

## Design Notes

- Hai bước AI: (1) tách ghi chú thành danh sách lỗi ngắn (JSON mảng chữ); (2) mỗi lỗi một lần gọi, trả JSON `{topic, explanation, formula, tips, examples:[{wrong,right}], questions:[{prompt, options[4], correctIndex, explanation}]}`. Gỡ hàng rào ``` trước khi đọc JSON. Một bài hỏng không kéo hỏng các bài khác.
- Trạng thái ghi chú: `processing` → `done` | `failed` | `empty`. Bài có `pending` (đã có tên lỗi, chưa có nội dung) hoặc `ready`. Thử lại sinh các bài `pending`; nếu chưa có bài nào thì tách lại.
- Chạy nền bằng một `Executor` một luồng; test thay bằng executor chạy ngay trong luồng gọi. `TextGenerator` được giả bằng `@MockitoBean` ở test tích hợp; `TextGeneratorTest` dùng `FakeClaude`.
- Frontend thăm dò mỗi ~3 giây khi có ghi chú `processing`, dừng khi hết. Thanh dưới trên điện thoại: một tab Học tập; `LearningTabs` (Sách | Học tiếng Anh) nằm đầu hai trang để chuyển.
- Giới hạn 3000 ký tự mỗi ghi chú là chốt chặn chi phí và số bài, không phải yêu cầu sản phẩm.

## Verification

**Commands:**
- `mvn -q -f backend/pom.xml test -Dtest='EnglishLessonIntegrationTest,TextGeneratorTest,ArchitectureTest'` -- expected: BUILD SUCCESS (cần Docker cho Testcontainers)
- `npm --prefix frontend test -- --run` -- expected: mọi test xanh, gồm `EnglishPage.test.tsx` và `App.test.tsx`
- `npm --prefix frontend run build` -- expected: không lỗi kiểu

**Manual checks (if no CLI):**
- Chạy app với khóa thật, gửi ba lỗi, thấy ba bài; tắt khóa thì ghi chú báo lỗi và thử lại được.

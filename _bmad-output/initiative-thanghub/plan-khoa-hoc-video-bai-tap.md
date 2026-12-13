---
title: 'Khóa học tiếng Anh: tạo khóa, bài có video và bài điền chỗ trống; học và nộp bài'
type: feature
ticket: ''
created: '2026-12-10'
status: built
baseline_revision: 'ecdec891336dc2391fa2655695201cbe94176049'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md'
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md'
  - '{project-root}/docs/decisions/adr-file-sach-tren-r2.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Chủ dự án muốn tự học tiếng Anh theo khóa học có video và bài tập (bố cục như ảnh mẫu kiểu PREP), nhưng ThangHub chỉ có ghi lỗi, ôn tập và flashcard; không có chỗ để tự tải khóa học, video và bài tập lên.

**Approach:** Module backend mới `course` (bảng `crs_`) và feature frontend mới `courses`, gồm: trang Khóa học (lưới thẻ theo trình độ, chip lọc trình độ, ô tìm) → trang danh sách bài học của một khóa → màn học (video trái, bài điền chỗ trống phải, Gửi bài, chấm điểm, lưu lần nộp). Phần quản lý cho chủ dự án: tạo, sửa, xóa khóa và bài, sắp thứ tự bài, tải video, soạn bài tập.

**Success signal:** Chủ dự án tạo một khóa có một bài kèm video và đoạn hội thoại có chỗ trống, rồi từ menu Học tập mở khóa, mở bài, xem video tua được, điền, Gửi bài và thấy điểm cùng đáp án đúng; mở lại danh sách bài thì thấy điểm cao nhất.

## Boundaries & Constraints

**Always:**
- Module `course` chỉ phụ thuộc `core` (AD-1); thêm `courseIsIsolated` vào `ArchitectureTest` và thêm `course` vào danh sách isolated của các module khác. Frontend: feature `courses` không import feature khác; app dùng qua `index.ts`; chỉ `shared` import `@mui/`.
- ID UUID v7, giờ lưu UTC, hiện Asia/Ho_Chi_Minh; mọi API dưới `/api/v1/course/**` cần JWT; lỗi RFC 9457 kèm `field` qua `ApiProblem`.
- File (video, ảnh bìa) nằm trên R2 qua `R2Bucket`; key mới cho mỗi lần tải, lưu file trước rồi mới trỏ hàng vào, xóa file cũ sau cùng (như `BookFileService`). R2 chưa cấu hình thì app vẫn chạy, API file trả 503.
- Đáp án không trả về trước khi nộp; chấm phía server.
- Cập nhật `frontend/src/features/documentation/content.ts` với chức năng mới.
- Decision (2026-12-10): video tải lên qua backend như PDF Sách, tối đa 500 MB, mp4 hoặc webm; phát bằng link R2 ký sẵn (presigned GET) ngắn hạn, không cấu hình CORS.
- Decision (2026-12-10): ảnh bìa tải lên được (jpg/png/webp, tối đa 5 MB); khóa chưa có ảnh hiện thẻ màu kèm tên khóa.

**Never:**
- Cúp, tiến độ "x/y Units", nhiệm vụ hoàn thành khóa, tab Study Plan và Khóa học bổ trợ (đã ghi `deferred-work.md`).
- Dạng bài khác ngoài điền chỗ trống, Tài liệu học tập, nhiều section trong một bài, Teacher Bee AI, Lưu nháp.
- Không đụng module `english` (ghi lỗi, ôn tập, flashcard) và bảng `eng_`.
- Không dùng logo, hình ảnh hay tên PREP; giao diện theo DESIGN.md của ThangHub.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Nộp đúng hết | Bài có 3 chỗ trống, điền đúng cả 3 (khác hoa thường, thừa khoảng trắng) | `score 3/3`, từng chỗ trống có `correct: true` và đáp án | — |
| Nhiều đáp án chấp nhận | Chỗ trống `[[photos\|pictures]]`, điền `pictures` | Tính đúng | — |
| Nộp thiếu | Bỏ trống một ô | Ô đó tính sai, vẫn lưu lần nộp | — |
| Số đáp án lệch | Gửi 2 đáp án cho bài 3 chỗ trống | 400, `field: answers` | Không lưu |
| Bài chưa có bài tập | Bài không có chỗ trống nào | Màn học chỉ có video, không có nút Gửi bài | — |
| Soạn bài tập sai cú pháp | `[[]]` rỗng hoặc `[[` không đóng | 400, `field: exercise` | Không lưu |
| Video sai loại | File không phải mp4/webm, hoặc vượt 500 MB | 400 hoặc 413, `field: file` | Video cũ giữ nguyên |
| R2 chưa cấu hình | Tải hoặc phát video | 503 với thông báo tiếng Việt | Các phần khác vẫn chạy |
| Xóa khóa | Khóa có bài, video, lần nộp | Xóa hết hàng; file R2 xóa sau commit, lỗi thì chỉ log | — |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/com/thanghub/core/storage/R2Bucket.java` -- dùng lại để put/open/delete; thêm `presignGet(key, Duration)` dùng `S3Presigner` (có sẵn trong artifact `s3`), cùng endpoint, credentials, path-style.
- `backend/src/main/java/com/thanghub/book/BookFileService.java`, `R2BookFileStore.java`, `BookFileStore.java` -- mẫu cho lưu file: kiểm magic bytes, key mới, `discard` sau commit, `reach` đổi lỗi R2 thành 503. Chép mẫu vào `course`, không import từ `book` (AD-1).
- `backend/src/main/java/com/thanghub/book/BookController.java` -- mẫu multipart `resolve-lazily` và `@ExceptionHandler(MaxUploadSizeExceededException)` trả 413 đúng field.
- `backend/src/main/resources/application.yml` -- `spring.servlet.multipart.max-file-size: 50MB`, `max-request-size: 51MB`, `server.tomcat.max-swallow-size: 60MB` là trần chung; nâng theo giới hạn video, `BookFileService.check` vẫn tự giữ 50 MB cho PDF.
- `backend/src/main/resources/db/migration/` -- số lớn nhất trên mọi worktree là V33 (`thanghub-recall`, `thanghub-review`); dùng V34, kiểm lại bằng `sort -n` trên mọi worktree trước khi commit.
- `backend/src/test/java/com/thanghub/ArchitectureTest.java` -- `MODULES` dòng 14–15, các rule `isolated(...)`.
- `backend/src/test/java/com/thanghub/book/BookFileIntegrationTest.java` -- mẫu test tích hợp: Testcontainers, `MemoryStore` thay store thật qua `@TestConfiguration @Primary`, `accessToken()`.
- `frontend/src/app/routing.ts` -- `Section`, `PATHS` (khớp path chính xác); thêm `courses: "/courses"`, khóa và bài chọn bằng query `?course=…&lesson=…` (như `tasks?task=`).
- `frontend/src/app/navigation.ts:27-49`, `frontend/src/app/layout/LearningTabs.tsx`, `frontend/src/app/App.tsx:43,56-61` -- thêm "Khóa học" vào nhóm Học tập và `page()`.
- `frontend/src/features/english/api.ts`, `frontend/src/shared/api` -- mẫu `requestJson`, `jsonInit`; upload multipart dùng `apiFetch` với `FormData`.
- `frontend/src/shared/ui/*` -- `Card`, `Button`, `Dialog`, `PageHeader`, `ProgressBar`, `EmptyState`, `form/*`; dùng lại, không thêm thư viện UI.
- `frontend/src/features/documentation/content.ts` -- thêm mục Khóa học.

## Tasks & Acceptance

**Execution:**
- [x] `backend/src/main/resources/db/migration/V34__course.sql` -- bảng `crs_course` (id, title, level, description, cover_key, created_at), `crs_lesson` (id, course_id FK cascade, position, title, video_key, video_name, video_size, exercise_title, exercise_text, created_at; unique(course_id, position) deferrable), `crs_attempt` (id, lesson_id FK cascade, score, total, answers jsonb, created_at) -- lưu dữ liệu.
- [x] `backend/src/main/java/com/thanghub/core/storage/R2Bucket.java` -- thêm `presignGet` -- phát video có tua mà không cần CORS hay token trong thẻ `<video>`.
- [x] `backend/src/main/java/com/thanghub/course/` -- entity, repository, `CourseFileStore` + `R2CourseFileStore`, `CourseService` (CRUD khóa và bài, đổi thứ tự), `CourseFileService` (video, ảnh bìa), `GapFill` (phân tích và chấm), `CourseController` -- toàn bộ API.
- [x] `backend/src/main/resources/application.yml` -- `max-file-size: 500MB`, `max-request-size: 501MB`, `max-swallow-size: 510MB`; mỗi service tự kiểm giới hạn của mình (PDF 50 MB, video 500 MB, ảnh 5 MB).
- [x] `docs/decisions/adr-video-khoa-hoc-tren-r2.md` -- ghi quyết định: video và ảnh bìa trên R2 qua backend; phát video bằng presigned GET (khác ADR Sách: link ký có hạn, không CORS), vì thẻ `<video>` không gửi được JWT và cần tua.
- [x] `backend/src/test/java/com/thanghub/ArchitectureTest.java` -- thêm `course`.
- [x] `backend/src/test/java/com/thanghub/course/GapFillTest.java` -- unit test phân tích và chấm theo bảng I/O.
- [x] `backend/src/test/java/com/thanghub/course/CourseIntegrationTest.java` -- tạo khóa/bài, đổi thứ tự, tải video (store trong bộ nhớ), lấy bài không lộ đáp án, nộp, xóa; 401 khi không có token; 503 khi R2 tắt.
- [x] `frontend/src/features/courses/` -- `api.ts`, `CoursesPage.tsx` (lưới + chip + tìm + nút Quản lý), `CourseLessonsPage.tsx` (danh sách bài, thẻ khóa bên phải), `LessonPlayer.tsx` (toàn màn: Thoát, video trái thu gọn được, bài tập phải, Gửi bài, chọn bài khác ở đáy), `manage/*` (form khóa, form bài, tải video có thanh tiến độ, soạn bài tập có xem trước), `courses.css`, `index.ts`.
- [x] `frontend/src/features/courses/*.test.tsx` -- lọc theo trình độ và tìm; nộp bài hiện điểm và đáp án; form bài tập báo lỗi cú pháp.
- [x] `frontend/src/app/{routing.ts,navigation.ts,layout/LearningTabs.tsx,App.tsx,App.test.tsx}` -- route `/courses`, mục menu, tab.
- [x] `frontend/src/features/documentation/content.ts` -- mô tả chức năng.

**Acceptance Criteria:**
- Given đã đăng nhập, when mở Học tập → Khóa học, then thấy các khóa nhóm theo trình độ với số bài; chọn chip trình độ hoặc gõ tìm thì chỉ còn khóa khớp.
- Given một khóa có 3 bài, when mở khóa, then thấy bài đánh số 01–03 theo thứ tự đã sắp, mỗi bài hiện điểm cao nhất hoặc "Chưa làm".
- Given bài có video, when mở bài, then video phát và tua được; tải lại trang vẫn ở đúng bài (query trong URL).
- Given chủ dự án ở trang Quản lý, when tạo khóa, thêm bài, tải video và lưu bài tập, then người học thấy ngay nội dung đó; đổi thứ tự bài thì danh sách đổi theo.
- Given chưa nộp, when xem mạng của trình duyệt, then không có đáp án trong dữ liệu bài.

## Implementation Notes

- Làm trực tiếp trong phiên này, không dùng subagent: chủ dự án chưa cho phép subagent.
- Lệch so với plan: `crs_attempt.answers` là `text` chứa JSON (giống `eng_attempt`), không dùng `jsonb`. `crs_lesson` không có unique `(course_id, position)`; thứ tự được giữ bằng khóa hàng của khóa học khi thêm, xóa hoặc sắp lại, xóa bài thì đánh số lại 1..n.
- `R2Bucket.presignGet` ký link tại chỗ bằng `S3Presigner`; `CourseFileService.LINK_TTL` = 6 giờ. Link lỗi hoặc R2 tắt thì `coverUrl`/`videoUrl` là null, không trả 503.
- `/lessons/{id}` cho người học không có đáp án; `/lessons/{id}/source` (cho màn sửa) có. Chấm ở `GapFill.mark`.
- `useSection` (`frontend/src/app/routing.ts`) giờ giữ cả query và trả `[section, navigate, search]`, để Back giữa các trang trong cùng `/courses` vẫn vẽ lại. Trước đây đổi query cùng section không làm render lại.
- Thêm `apiUpload` (`shared/api/http.ts`, dùng XHR để có tiến độ) và `uploadJson` (`shared/api/request.ts`); thêm icon `CourseIcon`.
- Màn học là lớp phủ toàn màn hình (`.player`, z-index 1200). Ảnh bìa không có thì hiện khối nền `primary-tint` với tên khóa, không dùng gradient (theo DESIGN.md).
- Worktree mới cần `pnpm install --frozen-lockfile` (frontend dùng pnpm, không dùng npm).
- Migration V34: các worktree khác lớn nhất là V33 tại thời điểm build; kiểm lại trước khi gộp.
- Đã chạy: backend toàn bộ 469 test xanh (Postgres thật qua Testcontainers); frontend 287 test xanh, `tsc` và `vite build` không lỗi. Sau đó thêm 2 test cho bảng I/O (video cũ giữ nguyên khi file mới sai loại; bài không có chỗ trống thì không có nút Gửi bài), cả hai xanh.
- Chưa làm: chạy với R2 thật và video thật; chưa kiểm giới hạn body của nginx-proxy-manager.

## Plan Change Log

## Review Triage Log

**Pass 1 (quick, một reviewer subagent)**: high 1, medium 1, low 4, false 1, maybe-false 0.

| # | Finding | Verdict | Route | Evidence / action |
|---|---------|---------|-------|-------------------|
| 1 | `frontend/nginx.conf` để body tối đa 6 MB cho `/api/`, không có khối cho `/api/v1/course/`: video trên 6 MB bị nginx trả 413 dạng HTML; timeout 90s | high | patch (lệch quy trình: theo quy tắc là bad_plan vì Code Map sót file này; chọn vá vì cách sửa chỉ là một khối cấu hình giống khối Sách, phần còn lại của plan đúng) | Đã xác nhận ở `nginx.conf`. Thêm `location ^~ /api/v1/course/` với `client_max_body_size 501m`, `proxy_request_buffering off`, `proxy_read_timeout 900s`; sửa `deploy/README.md` và ADR |
| 2 | `statsOf` lấy `max(score)` và `max(total)` riêng, có thể ghép từ hai lần nộp khác nhau | medium | patch | Xác nhận: sửa bài tập 1→3 chỗ trống thì hiện điểm sai. Giờ chọn lần nộp có tỉ lệ cao nhất và giữ tổng của nó; thêm test `theBestScoreKeepsTheTotalOfItsOwnHandIn` |
| 3 | `tooLarge` báo "Video tối đa 500 MB" cả cho ảnh bìa | low | patch | Đổi thông báo thành `UPLOAD_TOO_LARGE`, nói cả hai giới hạn |
| 4 | Đúng/sai dùng màu thu/chi, trái DESIGN.md | low | patch | Ô đúng bỏ màu `income`, dùng viền `ink`; ô sai giữ `expense` vì luôn kèm chữ "Sai · đáp án", đúng quy tắc lỗi nhập liệu của DESIGN.md |
| 5 | Chữ màu `primary` để trang trí trên số bài, số chỗ trống, ảnh bìa trơn | low | patch | Đổi sang `var(--ink)` trên nền `primary-tint`, như `badge-archived` |
| 6 | Màn học `role="dialog" aria-modal` mà Esc không đóng | low | patch | Esc đóng thì mất bài đang làm; đổi thành `role="region"` vì đây là một trang toàn màn hình, không phải hộp thoại |
| 7 | Không có test render `LessonForm` để kiểm lỗi cú pháp | false | reject | `CoursesPage.test.tsx` có test "shows the problem in the lesson form while typing": render `LessonForm` và kiểm chữ "chưa đóng" |

Sau khi vá: các test backend trong Verification xanh (course 16, GapFill 7, Architecture 7, BookFile 13), frontend 288 xanh, `vite build` không lỗi.

## Design Notes

**Cú pháp bài tập điền chỗ trống** -- chủ dự án gõ đoạn văn, chỗ trống đánh bằng `[[đáp án]]`, nhiều đáp án chấp nhận ngăn bằng `|`. Server lưu nguyên văn, khi trả cho người học thay mỗi chỗ trống bằng một ô đánh số:

```
Boy: It's by the phone - I used it again to take [[photos|pictures]] and forgot...
→ parts: [{text:"Boy: It's by ... take "}, {blank:1}, {text:" and forgot..."}]
```

Chấm: so sánh sau khi trim, gộp khoảng trắng, không phân biệt hoa thường. Kết quả nộp: `{score, total, results:[{blank, given, correct, answers}]}`.

**Trình độ** -- text tự do trên khóa (như `category` của Sách); chip lọc là danh sách trình độ các khóa đang có, theo thứ tự xuất hiện đầu tiên.

**Mẫu lưu file** -- chép mẫu `BookFileService` thay vì gộp thành dịch vụ dùng chung ở `core`: mới hai lần lặp, và mỗi module có quy tắc file riêng (loại, cỡ, key). Đến lần thứ ba mới gộp.

## Verification

**Commands:**
- `cd backend && mvn -q test -Dtest='GapFillTest,CourseIntegrationTest,ArchitectureTest,BookFileIntegrationTest'` -- expected: xanh (Sách vẫn giữ 50 MB).
- `cd frontend && npx vitest run src/features/courses src/app src/architecture.test.ts` -- expected: xanh.
- `cd frontend && npm run build` -- expected: không lỗi `tsc` và `vite`.

**Manual checks:**
- Proxy nginx-proxy-manager trước app phải cho body đến 500 MB (`client_max_body_size`); kiểm khi tải video thật.
- Chạy app với R2 thật: tải một video mp4 khoảng 100 MB, phát và tua trong màn học.


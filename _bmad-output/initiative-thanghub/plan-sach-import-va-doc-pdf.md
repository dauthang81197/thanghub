---
title: 'Import sách PDF và đọc ngay trong app'
type: feature
ticket: ''
created: '2026-12-04'
status: built
baseline_revision: '5e9a3b29605891793b52a4c4fdc2aeabfdf68586'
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
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Module Sách chỉ lưu thông tin và ghi chú; không có chỗ đưa file PDF vào và không đọc được sách trong app.

**Approach:** Import file PDF, lưu trên Cloudflare R2, đọc bằng pdf.js ngay trong ThangHub. Xong khi: chọn một file PDF, tải lại trang, mở đọc được và quay lại đúng trang đang đọc.

## Boundaries & Constraints

**Always:**
- Chủ dự án chốt: trình đọc pdf.js trong app (máy tính và điện thoại, nhớ trang); tối đa 50 MB mỗi file; file lưu trên Cloudflare R2; có cả "Import PDF" (tạo sách mới) lẫn gắn/thay file cho sách đã có.
- Bucket R2 để riêng tư; khóa chỉ nằm ở backend, lấy từ biến môi trường, không commit (repo công khai).
- Thiếu cấu hình R2 thì app vẫn chạy, chỉ các API file trả 503.
- Module `book` chỉ phụ thuộc `core`, bảng tiền tố `book_` (AD-1, AD-3); API cần xác thực, lỗi RFC 9457 kèm `field`; Flyway V15; thêm hướng dẫn vào `/documentation`.

**Never:** Không sửa logic của các thay đổi chưa commit (chatbot, cột chọn Task) và không commit hộ. Không EPUB, OCR, tìm chữ, highlight, chọn/copy chữ, ảnh bìa, chia sẻ, nút gỡ file riêng. Không presigned URL, không tự tạo bucket hay gọi R2 thật khi test.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Import | PDF ≤ 50 MB | 201, sách mới "Muốn đọc", tên = tên file bỏ `.pdf` (cắt 300 ký tự) | |
| Gắn/thay | PDF cho sách đã có | File mới thay file cũ, trang đọc về 1, object cũ bị xóa; thông tin sách giữ nguyên | |
| Sai loại | Rỗng hoặc không bắt đầu bằng `%PDF-` | Không lưu gì | 400, `field=file` |
| Quá lớn | > 50 MB | Giao diện chặn trước khi gửi; API cũng từ chối | 413, `field=file` |
| R2 lỗi / chưa cấu hình | Import hoặc đọc | Không tạo sách dở dang; file cũ còn nguyên | 503, thông báo rõ |
| Không có file | Đọc sách chưa gắn file, hoặc sách đã xóa | | 404 |
| Nhớ trang | Lật tới trang n, đóng, tải lại, mở | Mở đúng trang n | `page` < 1: 400; lưu trang lỗi thì vẫn đọc tiếp |
| Xóa sách có file | Xác nhận xóa | Sách và object trên R2 bị xóa | Xóa object lỗi: sách vẫn xóa, ghi log key mồ côi |
| PDF hỏng / có mật khẩu | Mở đọc | Thông báo không mở được, quay lại danh sách | |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/com/thanghub/book/` -- `Book`, `BookController` (`/api/v1/book/books`, record `BookView`), `BookService` (`require` trả 404, `parse` kiểm lỗi theo field), `BookRepository`.
- `backend/src/main/java/com/thanghub/core/web/ApiProblem.java` -- tạo lỗi RFC 9457 (đang có sửa đổi chưa commit).
- `backend/src/main/resources/application.yml` -- chưa cấu hình multipart (mặc định Spring 1 MB); đang có sửa đổi chưa commit.
- `backend/src/main/resources/db/migration/V8__book_book.sql`, `V12__book_category.sql` -- schema sách.
- `backend/src/test/java/com/thanghub/book/BookIntegrationTest.java` -- mẫu test Testcontainers.
- `frontend/src/features/books/` -- `BooksPage.tsx`, `api.ts`, `components/BookRow.tsx`, `books.css`, `BooksPage.test.tsx` (fake backend qua `fetch`).
- `frontend/src/shared/api/` -- `apiFetch` gắn bearer token (nên không thể trỏ thẳng URL API vào `<iframe>`), `requestJson`, `FieldError`.
- `frontend/src/features/expense/components/chat/ChatImage.tsx` -- mẫu tải blob có xác thực rồi `URL.createObjectURL`.
- `frontend/src/app/routing.ts` -- router tự viết, chỉ khớp đường dẫn cố định.
- `frontend/nginx.conf` -- `client_max_body_size 6m`, phải nâng cho đường dẫn sách; `deploy/README.md` ghi giới hạn của nginx-proxy-manager.
- `deploy/k8s/20-backend.yaml` (RAM 512Mi), `10-postgres.yaml` (RAM 384Mi, PVC 5Gi), `40-backup.yaml` (`pg_dump` hằng ngày giữ 14 ngày trên đĩa node).
- `frontend/src/features/documentation/content.ts` -- mục `id: "sach"`.
- `backend/pom.xml` (đang sửa dở), `core/AppProperties.java`, `.env.example`, `deploy/docker-compose.yml`, `.github/workflows/ci-cd.yml` (bước tạo `thanghub-secrets`) -- mẫu truyền khóa bí mật như `ANTHROPIC_API_KEY`.
- `backend/src/test/java/com/thanghub/ArchitectureTest.java` -- luật cô lập module.

## Tasks & Acceptance

**Execution:**
- [x] `backend/pom.xml` -- thêm AWS SDK v2 `s3` -- R2 tương thích S3.
- [x] `backend/src/main/resources/db/migration/V15__book_file.sql` -- thêm `file_key`, `file_name`, `file_size`, `last_page` vào `book_book`.
- [x] `backend/.../book/BookFileStore.java`, `R2BookFileStore.java` -- interface put/get/delete và bản R2; cấu hình `app.r2.{endpoint,access-key-id,secret-access-key,bucket}`.
- [x] `backend/.../book/{Book,BookService,BookController}.java` -- `POST /books/import`, `PUT|GET /books/{id}/file` (multipart `file`, tải xuống dạng stream), `PUT /books/{id}/page`; `BookView` thêm `fileName`, `fileSize`, `lastPage`; xóa sách xóa object.
- [x] `backend/src/main/resources/application.yml` + handler lỗi quá cỡ -- multipart 50 MB, 413 đúng RFC 9457.
- [x] `backend/src/test/java/com/thanghub/book/BookFileIntegrationTest.java` -- store giả trong bộ nhớ; phủ ma trận và 401.
- [x] `frontend/package.json`, `pnpm-lock.yaml`, `vite.config.ts` -- thêm `pdfjs-dist`, đưa worker và wasm (ảnh JPX/JBIG2 của sách scan) vào bản build.
- [x] `frontend/src/features/books/{api.ts,BooksPage.tsx,components/BookRow.tsx}` -- nút "Import PDF", "Gắn PDF"/"Thay PDF", "Đọc"; trạng thái đang tải lên; chặn file sai loại hoặc quá cỡ.
- [x] `frontend/src/features/books/components/BookReader.tsx`, `books.css` -- thay danh sách bằng trình đọc: trang trước/sau, nhảy trang, phóng to/thu nhỏ, mặc định vừa bề ngang, phím mũi tên, nút quay lại; tải pdf.js khi cần.
- [x] `frontend/src/features/books/BookPdf.test.tsx` -- giả lập pdf.js; import, gắn, lỗi, mở đúng trang, lưu trang.
- [x] `frontend/nginx.conf` -- `client_max_body_size 52m` chỉ cho `/api/v1/book/`; bảo đảm `.mjs`/`.wasm` đúng MIME.
- [x] `.env.example`, `deploy/docker-compose.yml`, `.github/workflows/ci-cd.yml`, `deploy/README.md` -- biến `R2_ENDPOINT`, `R2_ACCESS_KEY_ID`, `R2_SECRET_ACCESS_KEY`, `R2_BUCKET`; hướng dẫn tạo bucket, token; proxy cho phép 52 MB.
- [x] `docs/decisions/adr-file-sach-tren-r2.md`, `arch-spine-thanghub.md` -- ghi quyết định dùng R2: `pg_dump` không bao gồm file, xóa là mất hẳn.
- [x] `frontend/src/features/documentation/content.ts` -- thêm hướng dẫn vào mục `sach`.

**Acceptance Criteria:**
- Given đã cấu hình R2, when import một PDF rồi tải lại trang, then sách còn đó và nút "Đọc" hiển thị được nội dung trang.
- Given màn hình rộng 375 px, when đọc, then trang vừa bề ngang và các nút dùng được.
- Given bản build sau nginx (docker compose), when import file 40 MB và mở đọc, then không bị 413 và worker pdf.js chạy.
- Given sách không có file, when xem danh sách, then các thao tác cũ giữ nguyên.

## Implementation Notes

- Làm trực tiếp trong phiên (không dùng subagent). Phiên khác commit chatbot (`2a5e792`) trong lúc làm; commit đó không chứa thay đổi của story này, nên diff của story là cây làm việc so với `HEAD`.
- Phần file tách sang `BookFileService`. R2 cần `chunkedEncodingEnabled(false)`: mặc định SDK gửi body dạng aws-chunked qua HTTP.
- Thay file có bước xác nhận (nguyên tắc UX cho hành động phá hủy).
- Kiểm trên Chrome thật sau `nginx.conf` với backend giả: import PDF ~40 MB, đọc, lật trang, tải lại mở đúng trang; 1280 px và 375 px; worker chạy, không lỗi console. Sau bản vá review chạy lại: 264 test backend, 177 test frontend, build và Chrome đều đạt. Chưa kiểm với R2 thật, backend thật sau nginx, sách scan JBIG2/JPX, điện thoại thật.

## Plan Change Log

## Review Triage Log

Lượt 1 (quick): 12 phát hiện; high 0, medium 4, low 8, false 0, maybe-false 0. Vá 9, loại 3.

| # | Phát hiện | Verdict | Route | Bằng chứng / hành động |
|---|---|---|---|---|
| 1 | Ghi đồng thời làm mất file thay | medium | patch | Test mới đỏ trước khi sửa; khóa hàng khi ghi, lưu trang bằng một câu UPDATE theo `file_key`. |
| 2 | Sách đã xóa sống lại; hai lần thay để lại object mồ côi | medium | patch | Cùng gốc với 1, cùng bản vá. |
| 3 | Lưu trang muộn từ file cũ áp lên file mới | low | reject | Cần tab hoặc máy khác còn mở file cũ; sửa phải thêm tham số API. |
| 4 | Mở lại sách thấy trang cũ | medium | patch | Danh sách trong bộ nhớ cũ; nay chờ lưu xong và nạp lại trước khi mở. Có test. |
| 5 | Mở trình đọc làm mất trạng thái tải lên | medium | patch | Danh sách giữ mounted và ẩn. Có test. |
| 6 | Thiếu cmaps, standard fonts | low | patch | Chép kèm bản build, truyền URL cho pdf.js; nginx phục vụ được. |
| 7 | Stream tải lên không được đóng đủ | low | patch | Test đỏ khi bỏ bản vá. |
| 8 | Endpoint R2 gõ sai làm app không khởi động | low | patch | Test tái hiện NPE; nay ghi log và tắt phần file. |
| 9 | Lỗi mạng bị báo là file hỏng | low | patch | Tách lỗi tải khỏi lỗi mở. Có test. |
| 10 | Rời trình đọc không hủy tải | low | reject | Chỉ tốn băng thông; sửa thêm tham số và cơ chế hủy. |
| 11 | Hộp hỏi thay file không đặt focus | low | patch | `autoFocus` ở Hủy, thêm `role=group`; trả focus sau khi hủy chưa làm. |
| 12 | Object mất trên R2 báo 503 | low | reject | Chỉ xảy ra khi khôi phục dump cũ hoặc xóa tay trên R2; sửa thêm nhánh lỗi. |

## Design Notes

File đi qua backend cả hai chiều: giữ một cơ chế xác thực, không phải cấu hình CORS trên R2. Backend ghi và đọc theo stream để không giữ 50 MB trong RAM (giới hạn 512 Mi). Mỗi lần tải lên dùng key mới (`books/<bookId>/<uuid>.pdf`): ghi R2 trước, rồi cập nhật DB, rồi mới xóa object cũ, nên lỗi giữa chừng không làm mất file đang dùng. `Book.update` không được đụng các cột file.

## Verification

**Commands:**
- `cd backend && mvn -q test` -- expected: toàn bộ xanh.
- `cd frontend && pnpm test && pnpm build` -- expected: xanh.

**Manual checks:**
- Với khóa R2 thật trong `.env` (chủ dự án tự điền): chạy docker compose, import, đọc, thay, xóa; kiểm tra object trong bucket.

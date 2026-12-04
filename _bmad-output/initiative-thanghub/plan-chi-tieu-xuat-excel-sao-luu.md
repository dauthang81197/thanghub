---
title: 'Chi tiêu: xuất file Excel từ dữ liệu trong app và sao lưu'
type: feature
ticket: ''
created: '2026-12-04'
status: built
baseline_revision: 'cb94bc00828073a1b20a95500fff01b4f6458237'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md'
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md'
  - '{project-root}/_bmad-output/initiative-thanghub/plan-chi-tieu-nhap-excel.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Dữ liệu Chi tiêu đổi trong app thì không có file Excel nào cập nhật theo, và không có bản sao lưu.

**Approach:** Server tạo file Excel mới từ dữ liệu trong app, tự sao lưu lên R2 sau khi dữ liệu đổi, và cho tải về. Tín hiệu thành công: sau khi ghi một khoản, trong vài phút bản sao lưu của ngày đó chứa khoản đó, và nhập lại file đó không tạo khoản trùng.

## Boundaries & Constraints

**Quyết định:**
- App tạo file mới với số đã tính sẵn; không ghi vào sổ gốc, không công thức, không biểu đồ.
- Nơi sao lưu là Cloudflare R2, bucket riêng đã cấu hình cho Sách, tiền tố `backup/expense/`.
- Tự sao lưu khi dữ liệu nguồn đổi (kiểm tra 5 phút một lần); có nút "Sao lưu ngay" và tải về. Mỗi ngày một bản (bản sau trong ngày ghi đè), giữ 30 ngày có sao lưu gần nhất.

**Always:** Bucket để riêng tư, khóa chỉ ở môi trường backend, tải file qua API có đăng nhập. "Ngày" theo giờ Việt Nam. Repo công khai: không commit file, số liệu hay ghi chú thật.

**Never:** Không Google Drive. Không sửa file trên máy người dùng. Không đưa ngân sách, mục tiêu, task, lịch, sách vào file (không phải bản sao cả database). Không nút khôi phục mới.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Dữ liệu đổi | Thêm, sửa, xóa khoản, đổi tên danh mục, lưu kế hoạch | Lần kiểm tra kế tiếp ghi bản của hôm nay | |
| Không đổi | Dữ liệu nguồn như lần trước, kể cả sang ngày mới | Không tải lên | |
| Chưa có khoản nào | Không có giao dịch | Không tự sao lưu, không ghi đè bản cũ; "Sao lưu ngay" báo chưa có gì | 400 |
| Quá 30 bản | Đã có 30 ngày | Xóa bản cũ nhất sau khi bản mới ghi xong | Xóa lỗi: thử lại lần sau |
| R2 chưa cấu hình | Thiếu biến `R2_*` | Vẫn tải file hiện tại được; phần sao lưu nói chưa cấu hình | Sao lưu, tải bản cũ: 503 |
| R2 lỗi | Tải lên thất bại | Giữ trạng thái cũ, hiện lỗi và giờ lỗi, tự thử lại | Nút: 503 tiếng Việt |
| Nhập lại file | File do app tạo, dữ liệu chưa đổi | 0 khoản mới, 0 dòng lỗi | |
| Ngày không có bản | Tải bản không tồn tại | | 404 |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/com/thanghub/book/R2BookFileStore.java` -- cách nối R2 đúng (path style, tắt checksum mới); test `R2BookFileStoreTest` dựng bằng 4 chuỗi, giữ nguyên. `ArchitectureTest` cấm expense dùng book.
- `.../expense/WorkbookReader.java` -- "Chi"+"Tiết kiệm" thành gửi/rút; `fold`; tối đa 5000 dòng.
- `.../expense/ImportService.java` -- trùng theo (ngày, loại, danh mục, số tiền, ghi chú).
- `.../expense/ReportService.java` -- `report(null,null)`: tối đa 24 tháng mới nhất.
- `.../expense/PlanService.java`, `PlanMath.java` -- `view()` cho giả định và số tính.
- `.../expense/PlanWorkbookReader.java` -- nhãn cột A mà "Điền từ Excel" đọc.
- `.../core/reminder/ReminderJob.java` -- `@EnableScheduling` đã bật.
- `backend/src/test/.../expense/PlanIntegrationTest.java` -- `MovableClock`.
- `frontend/src/features/assistant/api.ts` -- tải blob qua API có token.
- `frontend/src/features/expense/ExpensePage.tsx` -- `.expense-bar` cạnh "Nhập Excel".
- `deploy/k8s/20-backend.yaml` -- env backend, một replica. Migration mới nhất V23.

## Tasks & Acceptance

**Execution:**
- [x] `core/storage/R2Bucket.java`, `book/R2BookFileStore.java` -- chuyển phần nối R2 xuống core (put kèm content type, open, delete); book dùng lại.
- [x] `expense/ExportWorkbook.java` -- tạo xlsx theo Design Notes.
- [x] `expense/WorkbookReader.java` -- nhận thêm Loại "Gửi tiết kiệm", "Rút tiết kiệm", "Khoản chi".
- [x] `db/migration/V24__expense_backup.sql`, `expense/BackupService.java`, store, job -- dấu vân tay dữ liệu nguồn, một bản mỗi ngày, giữ 30, trạng thái lỗi; job chỉ chạy khi `app.expense.backup.auto`.
- [x] `expense/BackupController.java` -- `GET /api/v1/expense/export`, `GET`/`POST /api/v1/expense/backup`, `GET /api/v1/expense/backup/{day}`.
- [x] `application.yml`, `deploy/k8s/20-backend.yaml`, `.env.example` -- auto mặc định tắt, bật trên server.
- [x] `frontend/src/features/expense/` -- nút "Xuất Excel" mở hộp thoại: tải file hiện tại, trạng thái, "Sao lưu ngay", danh sách bản theo ngày để tải; dùng được ở 375px.
- [x] test backend (R2 giả trong bộ nhớ, đồng hồ cố định) cho matrix và vòng xuất rồi nhập; test frontend cho hộp thoại.
- [x] `content.ts`, `EXPERIENCE.md` -- mô tả; ghi rõ file không gồm ngân sách và mục tiêu.

**Acceptance Criteria:**
- Given file đã xuất, when đọc bằng "Điền từ Excel" của tab Kế hoạch, then các giả định đọc lại đúng và không ô nào báo thiếu.
- Given máy chạy local không đặt auto, when dữ liệu đổi, then không có gì tự tải lên R2.

## Implementation Notes

- Làm trực tiếp trong phiên chính; người dùng chỉ cho chạy 1 subagent review.
- Thêm `EXPENSE_BACKUP_AUTO` vào `deploy/docker-compose.yml` (mặc định false) và mục mô tả trong `deploy/README.md`.
- Lỗi sao lưu gần nhất giữ trong bộ nhớ: một replica, job thử lại mỗi 5 phút nên sau khởi động lại lỗi còn đó sẽ hiện lại.
- Test tạm (đã xóa, file xuất cũng đã xóa) với sổ thật: nhập, xuất, nhập lại file xuất: mọi khoản là "đã có", 0 khoản mới, 0 dòng lỗi; "Điền từ Excel" trên file xuất cho cùng giả định, không thiếu ô.

## Plan Change Log

## Review Triage Log

| # | Phát hiện | Verdict | Bằng chứng | Route |
|---|-----------|---------|------------|-------|
| 1 | Lỗi sao lưu đã ghi không được thử lại hay xóa khi dữ liệu không đổi | medium | `backUpIfChanged` trả về sớm khi dấu vân tay trùng | patch: còn lỗi thì vẫn thử; test |
| 2 | Hơn 5000 khoản thì file xuất không nhập lại được | low | `WorkbookReader.MAX_ROWS` | defer: giới hạn thuộc kế hoạch đã duyệt trước |
| 3 | Ghi chú quy tắc mất dòng trống và thụt đầu dòng khi đọc lại | low | `rules()` bỏ dòng trống, cắt khoảng trắng | patch: ghi cả ghi chú vào một ô; test |
| 4 | Khoản trước năm 1900 xuất thành ngày hỏng, mất ngày | low | Excel không có ngày trước 1900; `parseDate` vẫn nhận | patch: ghi dạng chữ; test |
| 5 | Tải lên R2 chậm làm trễ nhắc việc | medium | mọi `@Scheduled` dùng chung một luồng | patch: pool 2 luồng |

## Design Notes

Sheet trong file:
- "Giao dịch": Ngày, Loại, Danh mục, Số tiền, Ghi chú; cũ trước. Thu→"Thu", chi→"Chi". Gửi/rút ở danh mục "Tiết kiệm" → "Chi", số dương/âm như sổ; ở danh mục khác → "Gửi tiết kiệm"/"Rút tiết kiệm". Khoản chi ở danh mục "Tiết kiệm" → "Khoản chi". Chữ ghi dạng chuỗi, không thành công thức.
- "Tổng hợp", "Chi theo danh mục": từ `ReportService` (24 tháng).
- Khi có kế hoạch: "Kế hoạch tiết kiệm", "Quỹ dự phòng", "Dự báo đến Tết" gồm giả định ở nhãn `PlanWorkbookReader` đọc (kèm dòng "Kỳ lương" đầu, tiêu đề "mùng 1 = dd/mm/yyyy", "QUY TẮC"), khoản phải trả và bảng đã tính.

Dấu vân tay = SHA-256 của dòng "Giao dịch" cộng giả định kế hoạch; số tính theo hôm nay không tham gia, nên sang ngày mới không tự sinh bản.

Auto mặc định tắt để máy dev dùng chung khóa R2 không ghi đè bản của server.

R2 đưa xuống core thay vì chép 40 dòng sang expense.

## Verification

**Commands:**
- `cd backend && mvn test` -- expected: pass
- `cd frontend && pnpm test && pnpm build` -- expected: pass

**Manual checks:**
- Test tạm (không commit): nhập sổ thật, xuất, nhập lại file xuất: 0 khoản mới, 0 lỗi.

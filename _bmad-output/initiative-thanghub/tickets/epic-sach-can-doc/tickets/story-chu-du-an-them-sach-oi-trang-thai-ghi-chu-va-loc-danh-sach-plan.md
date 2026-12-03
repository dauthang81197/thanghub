---
title: 'Chủ dự án thêm sách, đổi trạng thái, ghi chú và lọc danh sách'
type: feature
ticket: '1'
created: '2026-12-03'
status: built
baseline_revision: '95f21310b7119ad89b77031d896790872f7276e3'
route: full
route_source: auto
risk: low
review: quick
review_source: auto
lenses_ran: [quick-inline]
review_loop_iteration: 0
context:
  - _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md
  - _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Chủ dự án chưa có chỗ ghi sách cần đọc: chưa thêm được sách, theo dõi muốn đọc/đang đọc/đã đọc, hay giữ ghi chú.

**Approach:** Thêm module `book` (bảng `book_book`, API `/api/v1/book/books`) và mục "Sách" trong app: một danh sách lọc theo trạng thái, tìm theo tên, mỗi sách một ô ghi chú, sửa và xóa có xác nhận. Làm theo khung của module `expense`.

## Boundaries & Constraints

**Always:** bảng tiền tố `book_`, UUID v7, `created_at` UTC; `book` chỉ phụ thuộc `core`; mọi API cần JWT; lỗi RFC 9457 kèm `field`; mỗi thay đổi schema là một file Flyway; sửa dữ liệu dùng chung một bộ kiểm tra với thêm; tên trùng được phép; xóa là xóa hẳn có xác nhận.

**Never:** ngày đọc, đánh giá sao, link, ảnh bìa, nhiều ghi chú, Kanban, gợi ý sách; đổi code chi tiêu hay danh mục; story khác của epic khác (task, lịch).

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Thêm sách | `title="Sapiens"`, không tác giả, không trạng thái | 201, trạng thái `want`, còn sau tải lại | — |
| Thêm với trạng thái | `status="reading"` hoặc `"done"` | Lưu đúng trạng thái | — |
| Dữ liệu sai | tên trống/toàn khoảng trắng, tên > 300, tác giả > 200, ghi chú > 5000, trạng thái lạ | Không lưu | 400 có `field` (`title`, `author`, `note`, `status`) |
| Đổi trạng thái | want → reading → done → want | Mỗi lần đúng trạng thái mới | — |
| Ghi chú | nhập, sửa, xóa trắng | Còn sau tải lại; trắng thì `null` | — |
| Lọc và tìm | `status=reading`, `q=sap` (không phân biệt hoa thường) | Chỉ sách khớp; kết hợp được | status lạ: 400 `status` |
| Rỗng | không có sách / không khớp | Danh sách rỗng, giao diện báo chưa có | — |
| Sửa/xóa | đổi tên, tác giả; xóa có xác nhận, hủy | Cập nhật / biến mất / giữ nguyên | id đã xóa: 404 |
| Trùng tên | hai sách cùng tên | Cả hai lưu | — |
| Chưa đăng nhập | không token | — | 401 Problem Details |
| Tải nhanh | 500 sách | Danh sách dưới 3 giây | — |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/com/thanghub/expense/{ExpenseEntry,ExpenseService,ExpenseController}.java` -- mẫu entity/service/controller để theo; `ApiProblem` (core.web), `UuidV7` (core.common), bean `Clock`
- `backend/src/main/resources/db/migration/` -- thêm `V8__book_book.sql`
- `backend/src/test/java/com/thanghub/ArchitectureTest.java` -- luật cô lập `book` đã có, hết rỗng khi có code
- `backend/src/test/java/com/thanghub/expense/UnusualSpendingIntegrationTest.java` -- mẫu đăng nhập giả + MockMvc
- `frontend/src/{App.tsx,expenseApi.ts,Dialog.tsx,CategoryManager.tsx,styles.css}` -- mẫu gọi API, nav (mục "Sách" đang là "Sắp có"), hộp thoại, hàng sửa tại chỗ
- `frontend/src/docs-content.ts` -- thêm mục "Sách" (quy ước dự án)

## Tasks & Acceptance

**Execution:**
- [x] `db/migration/V8__book_book.sql` -- bảng `book_book` (id, title, author, status check, note, created_at)
- [x] `book/{Book,BookRepository,BookService,BookController}.java` -- `GET/POST /api/v1/book/books`, `PUT/DELETE /{id}`; kiểm tra chung; lọc status và q
- [x] `frontend/src/bookApi.ts`, `BooksPage.tsx`, `App.tsx`, `styles.css` -- trang Sách: thêm, danh sách, lọc, tìm, đổi trạng thái, ghi chú, sửa, xóa xác nhận; nav bật mục Sách
- [x] `frontend/src/docs-content.ts` -- mục "Sách"
- [x] Test backend `BookIntegrationTest` -- mọi dòng ma trận, 401, 500 sách, đếm ngày theo `created_at`
- [x] Test frontend `BooksPage.test.tsx` và sửa `App.test.tsx` nếu nav đổi

**Acceptance Criteria:**
- Theo 14 tiêu chí của story 3.1 (R1–R5), mỗi tiêu chí có test chạy qua.

## Implementation Notes

Triển khai trực tiếp (không dùng subagent). Chạy thật: `mvn verify` 135 test xanh (thêm 15 test `BookIntegrationTest`, gồm 500 sách dưới 3 giây, 401, đếm ngày theo `created_at`, ArchUnit giữ xanh với module `book` thật); `pnpm test` 65 test xanh (thêm 10 test `BooksPage` và 1 test điều hướng ở `App.test.tsx`; chạy 3 lần liên tiếp đều xanh), `pnpm build` và `tsc` xanh. Mọi dòng ma trận I/O có test chạy qua.

Lệch nhỏ so với plan: giao diện tải cả danh sách một lần rồi lọc và tìm ngay trên trình duyệt (kèm số lượng từng trạng thái); tham số `status` và `q` của API vẫn có và có test, nhưng giao diện chưa dùng. Đường dẫn `/books` thêm vào bộ định tuyến nhỏ ở `App.tsx` như `/documentation`. Thanh tab điện thoại thêm "Sách" (5 mục). Không xem giao diện bằng mắt trong trình duyệt.

## Plan Change Log

## Review Triage Log

Review `quick` do người build tự rà trong phiên (không có subagent độc lập), đọc diff đối chiếu 14 tiêu chí và ma trận I/O.

| Verdict | Route | Evidence |
|---|---|---|
| low | accept | Sửa sách ở hộp thoại mà sách đã bị xóa (404): hộp thoại báo lỗi nhưng danh sách chưa nạp lại đến khi đóng và thao tác khác; đổi trạng thái, ghi chú và xóa thì nạp lại ngay (có test) |
| low | accept | Tìm theo tên không bỏ dấu tiếng Việt ("su" không khớp "Sử"); đúng với "chứa chuỗi", chưa ai yêu cầu |
| low | accept | Nhấn đổi trạng thái hai lần rất nhanh gửi hai PUT đầy đủ, kết quả sau cùng thắng; một người dùng nên chấp nhận |

## Design Notes

Trạng thái lưu `want`/`reading`/`done`, giao diện hiện Muốn đọc/Đang đọc/Đã đọc. Lọc `q` làm trong Java (không phân biệt hoa thường, `Locale.ROOT`) để khỏi xử lý ký tự đặc biệt của LIKE; ổn với vài trăm sách. Sách mới nhất lên đầu. Đổi trạng thái gửi `PUT` đầy đủ; không thêm `PATCH`.

## Verification

**Commands:**
- `cd backend && mvn -q verify` -- expected: BUILD SUCCESS (cần Docker)
- `cd frontend && pnpm test && pnpm build` -- expected: xanh

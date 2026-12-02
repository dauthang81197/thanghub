---
title: 'Chủ dự án tạo danh mục và ghi một khoản thu/chi rồi thấy nó trong danh sách tháng'
type: feature
ticket: '1'
created: '2026-12-02'
status: built
baseline_revision: '6e8dce30f8f7eecaf30e8fc8fa2d4d0a5104391d'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick-inline]
review_loop_iteration: 0
context:
  - _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Có đăng nhập nhưng chưa có chức năng nghiệp vụ nào. Chủ dự án chưa ghi được khoản thu/chi, và chưa có danh mục dùng chung ở `core`.

**Approach:** Thêm danh mục ở `core` (bảng `core_category`) và module `expense` (bảng `expense_entry`) với API tạo/liệt kê, cộng một trang React để tạo danh mục, ghi khoản và xem danh sách tháng hiện tại. Làm theo khung của story 1.1.

## Boundaries & Constraints

**Always:** `numeric(14,2)` + mã tiền `VND`; ngày là `date`, mặc định hôm nay giờ Asia/Ho_Chi_Minh; `created_at` UTC; UUID v7; bảng có tiền tố module; module `expense` chỉ gọi `core` qua service công khai; REST dưới `/api/v1`; lỗi theo RFC 9457 kèm tên trường sai; mọi API cần JWT; mỗi thay đổi schema là một file Flyway; không `user_id` (một người dùng, đã hoãn từ story 1.1).

**Never:** dashboard, tổng, đổi tháng (2.2); sửa, xóa khoản, đổi tên, lưu trữ danh mục (2.3); đổi tiền tệ; ngân sách, cảnh báo, mục tiêu; số thực `float/double` cho tiền; module khác gọi bảng của nhau.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Tạo danh mục | `{name:"Ăn uống"}` | 201, hiện trong danh sách, còn sau tải lại | — |
| Tên trống hoặc trùng | `""`, hoặc `ăn uống` khi đã có `Ăn uống` | Không tạo | 400 / 409 Problem Details, nêu trường `name` |
| Ghi khoản chi | `kind=expense, amount=50000, date=2026-12-02, categoryId, note` | 201, hiện trong danh sách tháng 12/2026 | — |
| Ghi khoản thu, không ngày | `kind=income`, không `date` | Ngày = hôm nay giờ VN | — |
| Dữ liệu sai | amount ≤ 0, không phải số, > 12 chữ số nguyên, > 2 thập phân; thiếu hoặc sai `categoryId`; ngày sai; `kind` lạ | Không lưu | 400 Problem Details có `field` |
| Số tiền lẻ | `0.10` rồi `0.20` | Trả đúng `0.10`, `0.20` | — |
| Danh sách tháng | Khoản tháng này và tháng trước; ngày cuối và đầu tháng | Chỉ tháng này, ngày mới trước; biên tháng đúng | — |
| Chưa đăng nhập | không token | — | 401 Problem Details |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/com/thanghub/core/auth/CoreUser.java`, `CoreUserRepository.java` -- mẫu entity/repository JPA cần theo
- `backend/src/main/java/com/thanghub/core/web/ProblemDetails.java` -- chỉ cho filter; controller dùng `ErrorResponseException`
- `backend/src/main/java/com/thanghub/core/SecurityConfig.java` -- `/api/**` đã cần xác thực, không sửa; bean `Clock` UTC dùng lại
- `backend/src/main/java/com/thanghub/core/common/UuidV7.java` -- sinh ID
- `backend/src/main/resources/db/migration/V1__core_user.sql` -- V2 và V3 theo sau
- `backend/src/test/java/com/thanghub/ArchitectureTest.java` -- đã có luật cô lập `expense`; rule `core` không phụ thuộc `expense` hết rỗng khi có code
- `backend/src/test/java/com/thanghub/core/auth/AuthIntegrationTest.java` -- mẫu Testcontainers + MockMvc + lấy access token
- `frontend/src/api.ts`, `App.tsx` -- `loadSession` đang bỏ access token sau `/me`; cần giữ token và gọi API

## Tasks & Acceptance

**Execution:**
- [x] `db/migration/V2__core_category.sql` -- `core_category(id, name, created_at)`, unique index trên `lower(name)` -- danh mục dùng chung
- [x] `db/migration/V3__expense_entry.sql` -- `expense_entry(id, kind check, amount numeric(14,2) check >0, currency, occurred_on date, category_id fk core_category, note, created_at)`, index `occurred_on` -- khoản
- [x] `core/web/ApiProblem.java` -- tạo `ErrorResponseException` 400/409 có property `field` -- lỗi nhất quán
- [x] `core/category/{Category,CategoryRepository,CategoryService,CategoryController}.java` -- tạo, liệt kê (`GET/POST /api/v1/categories`); service công khai cho `expense` tra theo id
- [x] `expense/{ExpenseEntry,ExpenseEntryRepository,ExpenseService,ExpenseController}.java` -- `POST /api/v1/expense/entries`, `GET /api/v1/expense/entries?month=YYYY-MM` (mặc định tháng hiện tại giờ VN); phân tích số tiền/ngày/loại bằng tay để lỗi nêu đúng trường
- [x] `frontend/src/api.ts` -- giữ access token, `apiFetch` tự refresh một lần khi 401
- [x] `frontend/src/{expenseApi.ts,ExpensePage.tsx}` + `App.tsx` -- tạo danh mục, form khoản, danh sách tháng; lỗi theo trường; số tiền định dạng VND
- [x] Test backend `CategoryIntegrationTest`, `ExpenseIntegrationTest` (Testcontainers) -- cover mọi dòng I/O, tiền tố bảng, đếm ngày theo `created_at`, 401; `ArchitectureTest` giữ xanh
- [x] Test frontend `ExpensePage.test.tsx` -- tạo danh mục, ghi khoản, hiện danh sách, hiện lỗi trường

**Acceptance Criteria:**
- Given đăng nhập, when tạo danh mục rồi ghi khoản chi, then khoản hiện trong danh sách tháng và còn sau khi tải lại (2.1 tiêu chí 1, 2, 3, 6)
- Given dữ liệu sai hoặc tên danh mục trùng, when gửi, then không lưu và lỗi nêu trường sai (4)
- Given 0,10 và 0,20, when xem lại, then đúng số đã nhập (5)
- Given chưa đăng nhập, when gọi API mới, then 401 Problem Details (7)
- Given khoản tạo ở các ngày chọn khác nhau, when đếm ngày theo `created_at`, then ra đúng (8)
- Given repo mới, when build và test cả hai phía, then xanh gồm ArchUnit và Flyway PG16; bảng `core_category`, `expense_entry` (9)

## Implementation Notes

Triển khai trực tiếp (không dùng subagent). Chạy thật: `mvn verify` 40 test xanh (PostgreSQL 16 qua Testcontainers, thêm 19 test cho danh mục và khoản); `pnpm test` 9 test xanh, `pnpm build` xanh. Mọi dòng của ma trận I/O có test chạy qua. `apiFetch` ở frontend giữ access token trong bộ nhớ và refresh một lần khi gặp 401, để các epic sau dùng chung.

## Plan Change Log

## Review Triage Log

Review `quick` do người build tự rà trong phiên (không có subagent độc lập), đọc toàn bộ diff đối chiếu tiêu chí 1-9 và ma trận I/O. Không có finding nào còn lại: số tiền dạng mũ (`1e3`, `1e999999999`) đã bị chặn hoặc chuẩn hóa đúng; POST được thử lại sau refresh an toàn vì 401 xảy ra trước khi xử lý; tên danh mục trùng được chặn cả ở service lẫn unique index.

## Design Notes

Phân tích tay để báo đúng trường: body nhận `amount`, `date`, `categoryId` dạng chuỗi rồi parse; sai thì `ApiProblem.badRequest("amount", "…")` (JSON `{ "field": "amount", ... }`). Quy tắc số tiền: `new BigDecimal(s)`, `signum() > 0`, `scale() <= 2`, `precision() - scale() <= 12`. Trả `amount` dạng chuỗi (`"0.10"`) để JS không làm tròn. Khoản không có `user_id`; khi mở nhiều người dùng phải thêm cột và migration riêng.

## Verification

**Commands:**
- `cd backend && mvn -q verify` -- expected: BUILD SUCCESS, test xanh (cần Docker)
- `cd frontend && pnpm test && pnpm build` -- expected: xanh

**Manual checks (if no CLI):**
- Chạy compose, đăng nhập, tạo danh mục, ghi một khoản chi và một khoản thu, tải lại trang vẫn thấy.

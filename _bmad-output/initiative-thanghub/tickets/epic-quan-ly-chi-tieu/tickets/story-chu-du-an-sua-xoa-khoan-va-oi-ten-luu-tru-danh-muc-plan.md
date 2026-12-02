---
title: 'Chủ dự án sửa, xóa khoản và đổi tên, lưu trữ danh mục'
type: feature
ticket: '3'
created: '2026-12-02'
status: built
baseline_revision: '59b61b9e62a77f5c68c05b3ece05fb4213b163d6'
route: full
route_source: auto
risk: low
review: quick
review_source: pinned
lenses_ran: [quick-inline]
review_loop_iteration: 0
context:
  - _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Khoản đã ghi và danh mục không sửa được: nhập nhầm là kẹt, danh mục đặt sai tên hay không còn dùng thì ở mãi trong danh sách.

**Approach:** Thêm sửa và xóa khoản (xóa hẳn, có bước xác nhận), đổi tên và lưu trữ/bỏ lưu trữ danh mục. Danh mục lưu trữ không còn để chọn khi ghi khoản mới nhưng khoản cũ và dashboard vẫn tính đủ. Tổng của dashboard tự đúng vì luôn tính lại từ các khoản hiện có.

## Boundaries & Constraints

**Always:** sửa và tạo dùng chung một bộ kiểm tra dữ liệu của 2.1; danh mục lưu trữ vẫn hiện tên ở khoản cũ và vẫn có trong tổng; tên danh mục không trống, không trùng (không phân biệt hoa thường) trừ chính nó; lỗi theo RFC 9457 kèm `field`; mọi API cần JWT; mỗi thay đổi schema là một file Flyway.

**Never:** xóa danh mục (chỉ lưu trữ); hoàn tác sau khi xóa khoản; lịch sử thay đổi; xóa mềm khoản; đổi cách tính tổng của 2.2; ngân sách, cảnh báo, mục tiêu.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Sửa khoản | Chi 50.000 "Ăn uống" → 80.000 "Đi lại" | Danh sách và dashboard hiện số mới; Ăn uống −50.000, Đi lại +80.000, tổng chi +30.000 | — |
| Sửa sang tháng khác | Đổi ngày sang tháng trước | Biến khỏi tháng này, hiện ở tháng trước, tổng hai tháng đúng | — |
| Sửa dữ liệu sai | Số tiền sai, thiếu danh mục, chọn danh mục đã lưu trữ khác | Khoản giữ nguyên | 400 Problem Details có `field` |
| Xóa khoản | Xác nhận xóa | Khoản biến mất, tổng giảm đúng, không hiện lại sau tải trang | — |
| Hủy xóa | Chọn hủy ở bước xác nhận | Khoản và tổng không đổi | — |
| Khoản không còn | Sửa hoặc xóa id đã xóa | — | 404 Problem Details; giao diện báo khoản không còn và nạp lại |
| Đổi tên danh mục | "Ăn uống" → "Ăn ngoài" | Khoản cũ và dashboard hiện tên mới | Tên trống 400, trùng tên khác 409, đều có `field` |
| Lưu trữ danh mục | Danh mục đã có khoản | Mất khỏi lựa chọn khi ghi khoản; khoản cũ và tổng vẫn có nó | Ghi khoản mới vào danh mục lưu trữ: 400 `categoryId` |
| Bỏ lưu trữ | Danh mục đã lưu trữ | Lại có trong lựa chọn | — |
| Chưa đăng nhập | Không token | — | 401 Problem Details |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/com/thanghub/core/category/{Category,CategoryRepository,CategoryService,CategoryController}.java` -- chỉ có tạo và liệt kê; thêm đổi tên, lưu trữ, bỏ lưu trữ
- `backend/src/main/java/com/thanghub/expense/ExpenseService.java` -- `create` đã kiểm tra dữ liệu; tách bộ kiểm tra để `update` dùng chung
- `backend/src/main/java/com/thanghub/expense/{ExpenseEntry,ExpenseController}.java` -- thêm cập nhật và `PUT`, `DELETE /entries/{id}`
- `backend/src/main/java/com/thanghub/core/web/ApiProblem.java` -- thêm 404
- `backend/src/main/resources/db/migration/` -- V4 thêm cột `archived`
- `backend/src/test/java/com/thanghub/expense/ExpenseIntegrationTest.java` -- mẫu helper đăng nhập và tạo dữ liệu
- `frontend/src/{expenseApi.ts,ExpensePage.tsx,ExpensePage.test.tsx}` -- thêm gọi API, nút sửa/xóa trên mỗi khoản, mục quản lý danh mục; fake backend trong test cần thêm các route mới

## Tasks & Acceptance

**Execution:**
- [x] `db/migration/V4__core_category_archived.sql` -- cột `archived boolean not null default false`
- [x] `core/category/*` -- đổi tên (kiểm tra như tạo, trùng với chính mình thì được), lưu trữ, bỏ lưu trữ; `PATCH /api/v1/categories/{id}`, `POST …/{id}/archive`, `POST …/{id}/unarchive`; danh sách trả thêm `archived`; id lạ trả 404
- [x] `core/web/ApiProblem.java`, `expense/ExpenseService.java`, `ExpenseEntry.java`, `ExpenseController.java` -- `PUT /api/v1/expense/entries/{id}`, `DELETE …/{id}` (204); dùng chung kiểm tra dữ liệu; danh mục lưu trữ bị từ chối khi chọn mới, vẫn cho giữ danh mục hiện tại của khoản; id lạ 404
- [x] `frontend/src/expenseApi.ts` -- `updateEntry`, `deleteEntry`, `renameCategory`, `setCategoryArchived`; `Category.archived`
- [x] `frontend/src/ExpensePage.tsx` (+ `CategoryManager.tsx`) -- sửa tại chỗ, xóa có bước xác nhận và hủy, báo 404; quản lý danh mục (đổi tên, lưu trữ, bỏ lưu trữ); lựa chọn ghi khoản chỉ có danh mục chưa lưu trữ
- [x] Test backend -- mọi dòng ma trận, kể cả tổng dashboard sau khi sửa và xóa, tên danh mục ở khoản cũ sau khi đổi tên hoặc lưu trữ, 401 các API mới
- [x] Test frontend -- sửa, xóa, hủy xóa, khoản không còn, đổi tên, lưu trữ, bỏ lưu trữ

**Acceptance Criteria:**
- Given khoản đã ghi, when sửa số tiền, danh mục hoặc ngày, then danh sách và dashboard của các tháng liên quan cập nhật đúng (2.3 tiêu chí 1, 2)
- Given dữ liệu sửa sai, when lưu, then khoản giữ nguyên và lỗi nêu đúng trường (3)
- Given khoản, when xóa và xác nhận, then biến mất và tổng giảm; hủy thì không đổi (4, 5); khoản không còn thì 404 (6)
- Given danh mục có khoản, when đổi tên, then khoản cũ và dashboard hiện tên mới; tên trống hoặc trùng bị từ chối (7)
- Given danh mục lưu trữ, when ghi khoản mới, then không chọn được, khoản cũ vẫn tính; bỏ lưu trữ thì chọn lại được (8, 9)
- Given chưa đăng nhập, when gọi API mới, then 401 (10)

## Implementation Notes

Triển khai trực tiếp (không dùng subagent). Chạy thật: `mvn verify` 59 test xanh (thêm 11 test sửa, xóa, đổi tên, lưu trữ); `pnpm test` 22 test xanh, `pnpm build` xanh. Mọi dòng ma trận I/O có test chạy qua. Thêm `CategoryManager.tsx` cho phần quản lý danh mục; `EntryForm` dùng chung cho ghi và sửa.

## Plan Change Log

## Review Triage Log

Review `quick` do người build tự rà trong phiên (không có subagent độc lập), đọc toàn bộ diff đối chiếu tiêu chí 1-10 và ma trận I/O. Không có finding nào còn lại: lỗi trùng tên khi đổi tên song song được bắt ở lần flush và trả 409; sửa khoản giữ danh mục đã lưu trữ của chính nó là chủ ý (Design Notes).

## Design Notes

Khoản đang thuộc một danh mục đã lưu trữ vẫn sửa được số tiền, ngày, ghi chú mà giữ nguyên danh mục đó; chỉ việc chọn một danh mục lưu trữ khác (hoặc ghi khoản mới vào nó) bị từ chối. Nếu không, lưu trữ một danh mục sẽ khóa luôn các khoản cũ của nó. Xóa là xóa hẳn dòng trong `expense_entry` (`delete`), vì mọi tổng đều tính lại từ bảng này nên không cần cập nhật gì thêm.

## Verification

**Commands:**
- `cd backend && mvn -q verify` -- expected: BUILD SUCCESS (cần Docker)
- `cd frontend && pnpm test && pnpm build` -- expected: xanh

**Manual checks (if no CLI):**
- Chạy compose: sửa một khoản và xem dashboard đổi, xóa một khoản, đổi tên rồi lưu trữ một danh mục.

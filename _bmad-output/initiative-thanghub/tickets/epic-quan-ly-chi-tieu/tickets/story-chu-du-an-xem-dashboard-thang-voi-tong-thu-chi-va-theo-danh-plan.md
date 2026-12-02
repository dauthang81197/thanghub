---
title: 'Chủ dự án xem dashboard tháng với tổng thu, chi và theo danh mục'
type: feature
ticket: '2'
created: '2026-12-02'
status: built
baseline_revision: '3d047e2035b1588a014daab430db45e4c19449b3'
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

**Problem:** Khoản thu/chi đã ghi được nhưng chưa có chỗ nhìn tổng: chủ dự án không thấy tháng này thu, chi bao nhiêu và tiền đi đâu.

**Approach:** Thêm API tổng hợp theo tháng (tính bằng SQL trên `numeric`) và biến trang chi tiêu thành dashboard: tổng thu, tổng chi, chênh lệch, tổng theo danh mục tách thu và chi, danh sách khoản, nút chuyển tháng. Mở trang là thấy tháng hiện tại.

## Boundaries & Constraints

**Always:** tiền cộng bằng `numeric` ở cơ sở dữ liệu, trả dạng chuỗi hai chữ số thập phân; tháng mặc định theo giờ Asia/Ho_Chi_Minh do server quyết; thu và chi phân biệt bằng nhãn chữ, số có dấu phân cách hàng nghìn và `₫`; lỗi theo RFC 9457 kèm `field`; mọi API cần JWT.

**Never:** sửa, xóa khoản, đổi tên, lưu trữ danh mục (2.3); biểu đồ, so sánh nhiều tháng, ngân sách, cảnh báo, mục tiêu, xuất file; đổi cách lưu khoản và danh mục của 2.1; cộng tiền bằng số thực ở JavaScript hoặc Java.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Tổng tháng | Thu 6.000.000 + 4.000.000, chi 3.000.000 + 2.000.000 | Thu 10.000.000, chi 5.000.000, chênh lệch +5.000.000 | — |
| Chi vượt thu | Chi lớn hơn thu | Chênh lệch là số âm, có dấu `-` | — |
| Theo danh mục | Chi Ăn uống 30.000 + 70.000, Đi lại 50.000; thu Lương 10.000.000 | Chi: Ăn uống 100.000 rồi Đi lại 50.000; thu: Lương 10.000.000 riêng | — |
| Mặc định tháng | Không chọn tháng | Tháng hiện tại giờ VN, ghi rõ tháng/năm | — |
| Chuyển tháng | Có khoản tháng này và tháng trước | Tổng, theo danh mục, danh sách đổi theo tháng chọn; biên cuối tháng đúng | `month` sai định dạng: 400 có `field` |
| Tháng trống | Không có khoản | Các tổng 0, thông báo chưa có khoản, không lỗi | — |
| Cộng chính xác | 0,10 + 0,20 + 0,30 chi | Tổng chi 0,60 | — |
| Tải nhanh | 2.000 khoản trong tháng | Tổng và danh sách hiện đủ dưới 3 giây | — |
| Chưa đăng nhập | Không token | — | 401 Problem Details |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/com/thanghub/expense/ExpenseService.java` -- đã có `listMonth` và phân tích `month`; tách phần phân tích để tổng hợp dùng chung
- `backend/src/main/java/com/thanghub/expense/ExpenseEntryRepository.java` -- thêm truy vấn `sum(amount)` nhóm theo loại và danh mục trong khoảng ngày
- `backend/src/main/java/com/thanghub/expense/ExpenseController.java` -- thêm `GET /api/v1/expense/summary`; tên danh mục lấy qua `CategoryService`
- `backend/src/test/java/com/thanghub/expense/ExpenseIntegrationTest.java` -- mẫu đăng nhập, helper tạo danh mục và khoản; thêm test tổng hợp
- `frontend/src/ExpensePage.tsx`, `expenseApi.ts` -- trang hiện có; `listEntries` chưa nhận tháng; `App.tsx` không đổi
- `frontend/src/ExpensePage.test.tsx` -- backend giả bằng `fetch`, mở rộng cho summary

## Tasks & Acceptance

**Execution:**
- [x] `expense/ExpenseEntryRepository.java` + `ExpenseService.java` -- tổng theo (loại, danh mục) trong tháng; tổng thu, chi, chênh lệch từ các nhóm đó -- tổng đúng, không sai số
- [x] `expense/ExpenseController.java` -- `GET /api/v1/expense/summary?month=` trả `month`, `totalIncome`, `totalExpense`, `balance`, `expenseByCategory[]`, `incomeByCategory[]` (danh mục lớn trước); `GET entries` giữ nguyên
- [x] `frontend/src/expenseApi.ts` -- `getSummary(month?)`, `listEntries(month?)`
- [x] `frontend/src/ExpensePage.tsx` -- dashboard: tiêu đề tháng/năm, nút tháng trước/sau, ba số tổng, hai bảng theo danh mục, danh sách; tạo khoản hay danh mục thì nạp lại; số có dấu, nhãn Thu/Chi
- [x] Test backend trong `ExpenseIntegrationTest` -- mọi dòng ma trận, kể cả 2.000 khoản dưới 3 giây và 401
- [x] Test frontend trong `ExpensePage.test.tsx` -- tổng, theo danh mục, chuyển tháng, tháng trống, chênh lệch âm

**Acceptance Criteria:**
- Given khoản thu, chi trong tháng, when mở dashboard, then đúng tổng thu, chi, chênh lệch và theo danh mục, tách thu chi (2.2 tiêu chí 1, 2)
- Given không chọn tháng, when mở, then tháng hiện tại giờ VN; chuyển tháng đổi mọi số và danh sách (3, 4, 5)
- Given tháng không có khoản, when xem, then các tổng bằng 0, có thông báo, không lỗi (6)
- Given 0,10, 0,20, 0,30, when xem tổng chi, then 0,60 (7)
- Given dashboard có thu và chi, when nhìn, then phân biệt bằng nhãn chữ, có dấu phân cách và đơn vị (8)
- Given 2.000 khoản, when mở, then dưới 3 giây (9); chưa đăng nhập thì 401 (10)

## Implementation Notes

Triển khai trực tiếp (không dùng subagent). Chạy thật: `mvn verify` 48 test xanh (thêm 8 test tổng hợp, gồm 2.000 khoản dưới 3 giây); `pnpm test` 15 test xanh, `pnpm build` xanh. Mọi dòng ma trận I/O có test chạy qua. Controller `expense` đổi gốc đường dẫn thành `/api/v1/expense` để có cả `/entries` và `/summary` như plan (đường dẫn `/entries` giữ nguyên).

## Plan Change Log

## Review Triage Log

Review `quick` do người build tự rà trong phiên (không có subagent độc lập), đọc toàn bộ diff đối chiếu tiêu chí 1-10 và ma trận I/O.

| Verdict | Route | Evidence |
|---|---|---|
| medium | patch | Bấm đổi tháng nhanh có thể làm phản hồi cũ ghi đè tháng mới; đã thêm bộ đếm yêu cầu trong `ExpensePage.reload` để bỏ phản hồi cũ |
| low | reject | Hai danh mục cùng tổng có thứ tự không xác định; chỉ đổi chỗ hiển thị, sửa thêm nhánh so sánh không đáng |

## Design Notes

Một truy vấn nhóm cho cả tổng lẫn theo danh mục: `select kind, categoryId, sum(amount) ... group by kind, categoryId`; tổng thu và chi là tổng của các nhóm cùng loại, chênh lệch = thu − chi. Chuỗi tiền luôn hai chữ số thập phân (`"0.60"`). Dấu `+` hiện ở giao diện, không nằm trong dữ liệu. Khi chưa chọn tháng, frontend để server quyết và lấy `month` từ phản hồi để tính tháng trước, sau.

## Verification

**Commands:**
- `cd backend && mvn -q verify` -- expected: BUILD SUCCESS (cần Docker)
- `cd frontend && pnpm test && pnpm build` -- expected: xanh

**Manual checks (if no CLI):**
- Chạy compose, ghi vài khoản thu và chi ở hai tháng, xem dashboard và chuyển tháng.

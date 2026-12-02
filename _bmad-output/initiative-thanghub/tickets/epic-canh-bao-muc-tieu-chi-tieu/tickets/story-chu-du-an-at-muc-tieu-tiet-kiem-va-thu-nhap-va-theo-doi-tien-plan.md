---
title: 'Chủ dự án đặt mục tiêu tiết kiệm và thu nhập và theo dõi tiến độ'
type: feature
ticket: '3'
created: '2026-12-02'
status: done
baseline_revision: '9987c44'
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

**Problem:** Chủ dự án muốn đặt mục tiêu tiết kiệm và mục tiêu thu nhập nhưng app chưa có chỗ nào để đặt và theo dõi.

**Approach:** Thêm mục tiêu tiết kiệm (tên, số tiền, hạn tùy chọn) với các khoản đã dành do chủ dự án tự ghi, hiện ở tab "Mục tiêu"; và mức thu mong muốn theo tháng (áp từ tháng đặt trở đi như ngân sách) hiện trên dashboard. Tiến độ luôn tính lại từ các khoản đã dành.

## Boundaries & Constraints

**Always:** tiền `numeric(14,2)`, chuỗi trong API, cộng bằng `BigDecimal`; quy tắc số tiền như 2.1; lỗi RFC 9457 kèm `field`; mọi API cần JWT; mỗi thay đổi schema là một file Flyway; xóa mục tiêu xóa cả khoản đã dành, có xác nhận; phần trăm là số thật (có thể trên 100%), còn thiếu không âm; thu màu xanh, chữ luôn đi kèm màu.

**Never:** tự tính tiến độ từ thu trừ chi; nhiều loại tiền; chia sẻ; cảnh báo trễ hạn; email; đổi tổng thu chi của dashboard (tiền đã dành là dữ liệu riêng).

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Tạo mục tiêu | "Quỹ du lịch", 20.000.000, hạn 30/06/2027 | Hiện trong danh sách, còn sau tải lại; hạn tùy chọn | Tên trống, số ≤ 0 hoặc sai, hạn sai: 400 có `field` |
| Thêm tiền đã dành | 3.000.000 vào mục tiêu 20.000.000 | 3.000.000 / 20.000.000 · 15% · còn thiếu 17.000.000 | ≤ 0 hoặc sai: 400 `amount` |
| Sửa, xóa khoản đã dành | Đổi số, xóa | Tổng, phần trăm, còn thiếu cập nhật | Không còn: 404, giao diện báo và nạp lại |
| Hoàn thành | Đã dành ≥ mục tiêu | "Hoàn thành", phần trăm thật, còn thiếu 0 | — |
| Sửa, xóa mục tiêu | Đổi tên, số, hạn; xóa | Tiến độ cập nhật; xóa kèm khoản đã dành, hủy xác nhận thì giữ | 404 nếu đã mất |
| Mục tiêu thu | Mức 15.000.000, thu 12.000.000 | "Thu 12.000.000 ₫ / 15.000.000 ₫ (80%)"; bỏ trống là bỏ mục tiêu | Số sai: 400 `amount` |
| Chưa đặt mức thu | — | Chỉ lời mời đặt | — |
| Số lẻ | 0,10 + 0,20 | 0,30 | — |
| Trạng thái | Trống, tải, lỗi | "Chưa có mục tiêu nào" + nút tạo; lỗi có "Thử lại" | — |
| Chưa đăng nhập | Không token | — | 401 |

</frozen-after-approval>

## Code Map

- `backend/src/main/resources/db/migration/V6__expense_goal.sql` -- `expense_goal`, `expense_goal_deposit` (xóa theo mục tiêu), `expense_income_target`
- `backend/.../expense/{Goal,GoalDeposit,IncomeTarget}*.java`, `GoalService`, `GoalController` -- `/api/v1/expense/goals` (+ `/deposits`); `BudgetService`/`BudgetController` thêm `income` và `PUT|DELETE /budgets/income`
- `backend/src/test/.../GoalIntegrationTest.java` -- mọi dòng ma trận
- `frontend/src/{expenseApi.ts,AmountDialog.tsx,GoalsPanel.tsx,BudgetPanel.tsx,ExpensePage.tsx,App.tsx,styles.css,docs-content.ts}` và `GoalsPanel.test.tsx`

## Tasks & Acceptance

**Execution:**
- [x] Migration V6 và entity, repository, service, controller cho mục tiêu, khoản đã dành, mức thu mong muốn
- [x] Test backend `GoalIntegrationTest` (20 test)
- [x] Frontend: API, tab "Mục tiêu", hộp thoại số tiền dùng chung, thẻ mục tiêu thu nhập
- [x] Test frontend `GoalsPanel.test.tsx` (13 test)
- [x] Cập nhật `docs-content.ts`

**Acceptance Criteria:**
- Given story 6.3 tiêu chí 1–9, when `mvn verify` và `pnpm test && pnpm build`, then xanh và mọi dòng ma trận có test chạy qua

## Implementation Notes

Triển khai trực tiếp (không dùng subagent; `hitl: false`, rủi ro thấp nên không hỏi duyệt plan). Chạy thật: `mvn verify` 111 test xanh (thêm 20); `pnpm test` 53 test xanh (thêm 13), `pnpm build` xanh. Mục tiêu thu nhập đi chung API `GET /budgets` (trường `income`) và dùng cùng kiểu "từ tháng này trở đi" như ngân sách. `parseAmount` của chi tiêu được dùng lại, nhận tên trường để báo đúng `target` hoặc `amount`.

## Plan Change Log

## Review Triage Log

Review `quick` do người build tự rà trong phiên.

| Verdict | Route | Evidence |
|---|---|---|
| low | patch | Tên danh mục "Chi bất thường" trong tài liệu trùng tiêu đề nên test heading bắt hai phần tử; đổi tiêu đề mục thành "Cảnh báo chi bất thường" |
| low | defer | `GoalService.get` đọc mọi khoản đã dành rồi lọc trong bộ nhớ; ổn cho một người dùng, đổi sang truy vấn theo mục tiêu nếu dữ liệu lớn |
| low | defer | Chưa xem bằng mắt trên trình duyệt thật (không có công cụ trình duyệt) |

## Design Notes

Tiền đã dành là bảng riêng, không phải khoản thu chi, nên không làm đổi tổng dashboard (có test). `deposits` trả về cùng mục tiêu, mới nhất trước, để giao diện sửa và xóa từng khoản mà không cần endpoint đọc thêm.

## Verification

**Commands:**
- `cd backend && mvn -q verify` -- expected: BUILD SUCCESS (cần Docker)
- `cd frontend && pnpm test && pnpm build` -- expected: xanh

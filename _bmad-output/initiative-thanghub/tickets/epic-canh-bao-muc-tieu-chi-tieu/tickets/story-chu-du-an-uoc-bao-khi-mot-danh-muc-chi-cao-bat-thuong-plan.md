---
title: 'Chủ dự án được báo khi một danh mục chi cao bất thường'
type: feature
ticket: '4'
created: '2026-12-02'
status: done
baseline_revision: '12189e3'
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

**Problem:** Một danh mục có thể chi gấp đôi mức thường mà không ai báo, vì chưa có ngân sách cho nó.

**Approach:** Thêm cảnh báo "chi bất thường" vào chung danh sách cảnh báo của 6.1: danh mục có chi tháng này hơn 1,5 lần trung bình tháng của 3 tháng liền trước (cả 3 tháng đều có chi) thì báo; tính trong SQL bằng `numeric`; ẩn được bằng cùng cơ chế ẩn.

## Boundaries & Constraints

**Always:** cộng và trung bình trong cơ sở dữ liệu bằng `numeric`; ngưỡng đúng 1,5 lần thì chưa báo; chỉ tháng hiện tại giờ VN; chỉ tính chi (không tính thu); chữ chứ không chỉ màu; dùng lại cơ chế ẩn của 6.1.

**Never:** học máy hay thống kê phức tạp; so cùng kỳ năm trước; chi bất thường theo từng khoản; email, job nền; đổi cách tính tổng dashboard.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Cao bất thường | 3 tháng trước mỗi tháng 500.000, tháng này 1.200.000 | "Đi lại cao bất thường: 1.200.000 ₫, thường khoảng 500.000 ₫" | — |
| Biên | Đúng 1,5 lần; hơn một chút | Không báo; báo | — |
| Thiếu dữ liệu | Thiếu chi một trong 3 tháng liền trước | Không báo, không lỗi | — |
| Tháng khác | Xem tháng cũ | Không báo | — |
| Ẩn | Bấm Ẩn | Biến mất đến hết tháng | — |
| Tải | 2.000 khoản nhiều tháng | Dưới 3 giây | — |

</frozen-after-approval>

## Code Map

- `backend/src/main/resources/db/migration/V7__expense_alert_unusual.sql` -- cho phép mức `unusual` trong bảng ẩn cảnh báo
- `backend/.../expense/{ExpenseEntryRepository,ExpenseService,BudgetService}.java` -- truy vấn lịch sử theo tháng và danh mục; `addUnusual`
- `backend/src/test/.../UnusualSpendingIntegrationTest.java`
- `frontend/src/{expenseApi.ts,BudgetPanel.tsx,styles.css,docs-content.ts,ExpensePage.test.tsx}`

## Tasks & Acceptance

**Execution:**
- [x] V7 và truy vấn `history` (SQL `numeric`), `addUnusual` trong `BudgetService`
- [x] Test backend `UnusualSpendingIntegrationTest` (9 test)
- [x] Frontend: hiện và ẩn cảnh báo, kiểu `unusual`
- [x] Test frontend, cập nhật `docs-content.ts`

**Acceptance Criteria:**
- Given story 6.4 tiêu chí 1–7, when `mvn verify` và `pnpm test && pnpm build`, then xanh và mọi dòng ma trận có test chạy qua

## Implementation Notes

Triển khai trực tiếp (không dùng subagent; `hitl: false`, rủi ro thấp). Chạy thật: `mvn verify` 120 test xanh (thêm 9); `pnpm test` 54 test xanh (thêm 1), `pnpm build` xanh. Phép so sánh dùng `2 x chi tháng này > tổng 3 tháng` (vì 1,5 x tổng/3 = tổng/2) nên chính xác, không phụ thuộc làm tròn mức trung bình hai chữ số.

## Plan Change Log

## Review Triage Log

Review `quick` do người build tự rà trong phiên.

| Verdict | Route | Evidence |
|---|---|---|
| low | defer | Tiêu chí 4 nói ẩn "cho tới khi mức đổi hoặc sang tháng mới"; cảnh báo bất thường chỉ có một mức nên khóa ẩn là (tháng, danh mục) và chỉ hiện lại sang tháng mới, không hiện lại khi số chi đổi. Lệch nhẹ so với câu chữ, chờ chủ dự án quyết nếu muốn |
| low | patch | Bỏ mục "sắp có" của 6.4 khỏi tài liệu và sửa test tiêu đề tài liệu |
| low | defer | Chưa xem bằng mắt trên trình duyệt thật |

## Design Notes

"Hơn 1,5 lần trung bình" được rút thành `2 x chi > tổng 3 tháng` để so sánh chính xác. Truy vấn chỉ giữ danh mục có đủ 3 tháng liền trước đều có chi (`having count(*) = 3`), nên tháng thiếu dữ liệu tự bị loại. Cảnh báo dùng chung kiểu `Alert` với mức `unusual`; `amount` là mức thường, `spent` là chi tháng này.

## Verification

**Commands:**
- `cd backend && mvn -q verify` -- expected: BUILD SUCCESS (cần Docker)
- `cd frontend && pnpm test && pnpm build` -- expected: xanh

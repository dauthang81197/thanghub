---
title: 'Chủ dự án đặt ngân sách tháng và được báo khi sắp chạm hoặc vượt'
type: feature
ticket: '1'
created: '2026-12-02'
status: done
baseline_revision: '1a62fea18d09bf61e09f009f2a759269fdc5e986'
route: full
route_source: auto
risk: medium
review: quick
review_source: auto
lenses_ran: [quick-inline]
review_loop_iteration: 0
context:
  - _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md
  - _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md
  - _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Dashboard chỉ cho nhìn lại chi tiêu; chủ dự án chưa đặt được ngân sách và không được báo khi sắp vượt.

**Approach:** Thêm ngân sách (một mức cho cả tháng, mức riêng tùy chọn cho từng danh mục, áp từ tháng đặt trở đi), mức dùng trên dashboard và cảnh báo 80% (sắp chạm) và 100% (vượt) tính ở backend, ẩn được, kèm chấm báo ở điều hướng. Cảnh báo tính khi mở app, không job nền.

## Boundaries & Constraints

**Always:** tiền `numeric(14,2)`, chuỗi trong API, cộng và trừ ở backend bằng `BigDecimal`; quy tắc số tiền như 2.1; lỗi RFC 9457 kèm `field`; mọi API cần JWT; mỗi thay đổi schema là một file Flyway, bảng tiền tố `expense_`, UUID v7; module `expense` chỉ gọi `core` qua service công khai; ngưỡng ≥ (đúng 80% hay 100% cũng tính); cảnh báo chỉ cho tháng hiện tại giờ VN; thu chi và cảnh báo luôn có chữ không chỉ màu.

**Never:** dự báo, nhắc ghi (6.2); mục tiêu (6.3); chi bất thường (6.4); email, job nền; chuyển dư sang tháng sau; đổi cách tính tổng hay API khoản và danh mục hiện có.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Đặt ngân sách tháng | 10.000.000 cho tháng M | Dashboard hiện đã chi, mức, %, còn lại, thanh; tháng trước M giữ mức cũ | — |
| Đặt, đổi, bỏ ngân sách danh mục | 3.000.000 cho "Ăn uống", đổi, bỏ | Theo dõi riêng; bỏ thì hết; danh mục lưu trữ giữ mức, hiện cuối kèm huy hiệu | — |
| Ngân sách sai | ≤ 0, không phải số, > 12 chữ số nguyên, > 2 thập phân | Không lưu, giữ số đã nhập | 400 có `field` |
| Vượt | Mức 10.000.000, chi 10.150.000 | "Vượt 150.000 ₫" bằng chữ, thanh đầy | — |
| Chưa đặt ngân sách | Không có mức | Chỉ lời mời "Đặt ngân sách", không cảnh báo | — |
| Sắp chạm / vượt | Danh mục 3.000.000, chi 2.400.000 rồi 3.000.000 | Băng "sắp chạm" rồi "vượt" (vượt thay sắp chạm); đúng ngưỡng tính | — |
| Sửa hoặc xóa khoản làm chi giảm | Dưới ngưỡng | Băng biến mất (tính lại) | — |
| Ẩn cảnh báo | Ẩn "sắp chạm" | Biến mất, mức dùng không đổi; lên 100% hoặc sang tháng mới thì hiện lại | — |
| Tháng khác tháng hiện tại | Xem tháng cũ | Có mức dùng, không có cảnh báo | — |
| Chấm báo | Có cảnh báo chưa ẩn | Mục Chi tiêu có chấm kèm chữ cho trình đọc | — |
| Chưa đăng nhập | Không token | — | 401 Problem Details |
| Tải trang | 2.000 khoản + ngân sách tháng và danh mục | Dưới 3 giây | — |

</frozen-after-approval>

## Code Map

- `backend/src/main/resources/db/migration/V5__expense_budget.sql` (mới) -- `expense_budget(id, category_id null fk core_category, effective_from date, amount numeric(14,2) null, created_at)` unique trên (category, tháng); amount null nghĩa là "bỏ từ tháng này"; `expense_alert_dismissal(id, month, scope, level, created_at)` unique ba cột
- `backend/src/main/java/com/thanghub/expense/{Budget,BudgetRepository,AlertDismissal,AlertDismissalRepository,BudgetService,BudgetController}.java` (mới) -- mức hiệu lực của tháng X = dòng mới nhất có `effective_from <= X` theo từng danh mục; usage và cảnh báo tính bằng `BigDecimal` (`spent*5 >= amount*4` là sắp chạm; `spent >= amount` là vượt); chỉ tháng hiện tại có cảnh báo
- `backend/src/main/java/com/thanghub/expense/{ExpenseService,ExpenseEntryRepository}.java` -- dùng lại `summarize` cho tổng chi; không đổi hành vi
- `backend/src/main/java/com/thanghub/core/web/ApiProblem.java` -- dùng `badRequest`, `notFound`; không đổi
- `backend/src/test/java/com/thanghub/expense/ExpenseIntegrationTest.java` -- mẫu helper đăng nhập, tạo danh mục, khoản (Testcontainers); thêm `BudgetIntegrationTest` mới cùng mẫu
- `frontend/src/{expenseApi.ts,ExpensePage.tsx,App.tsx,styles.css,docs-content.ts}` -- gọi API, thẻ Ngân sách, hộp thoại đặt ngân sách, băng cảnh báo, chấm báo, tài liệu
- `frontend/src/{ExpensePage,App}.test.tsx` -- fake backend thêm `/budgets`; mock App thêm `/budgets`

## Tasks & Acceptance

**Execution:**
- [x] `V5__expense_budget.sql` -- hai bảng, ràng buộc
- [x] `expense/Budget*`, `AlertDismissal*`, `BudgetService`, `BudgetController` -- `GET /api/v1/expense/budgets?month=`, `PUT|DELETE /budgets/total?month=`, `PUT|DELETE /budgets/categories/{id}?month=`, `POST /alerts/dismiss`
- [x] `BudgetIntegrationTest` -- mọi dòng ma trận, 401, hiệu năng 2.000 khoản
- [x] `frontend/src/expenseApi.ts` -- kiểu và hàm gọi API
- [x] `frontend/src/ExpensePage.tsx` + `styles.css` -- thẻ Ngân sách và hộp thoại, băng cảnh báo có nút "Ẩn", `onAlerts` báo số cảnh báo lên App
- [x] `frontend/src/App.tsx` -- chấm báo ở mục Chi tiêu
- [x] Test frontend -- đặt, sửa, bỏ, vượt, cảnh báo, ẩn, chấm báo, lỗi theo trường
- [x] `frontend/src/docs-content.ts` -- đưa "Ngân sách và cảnh báo" sang đã có, bỏ khỏi "sắp có" (6.1)

**Acceptance Criteria:**
- Given story 6.1 tiêu chí 1–10, when `mvn verify` và `pnpm test && pnpm build`, then xanh và mọi dòng ma trận có test chạy qua
- Given API ngân sách, when không token, then 401

## Implementation Notes

Triển khai trực tiếp (không dùng subagent). Chạy thật: `mvn verify` 82 test xanh (thêm 23 test trong `BudgetIntegrationTest`: mọi dòng ma trận, ngưỡng đúng 80% và 100%, 2.000 khoản dưới 3 giây, 401; sửa dọn bảng trong `ExpenseIntegrationTest`); `pnpm test` 38 test xanh (thêm 7 test ngân sách và cảnh báo, 1 test chấm báo), `pnpm build` xanh. Phần giao diện ngân sách nằm riêng ở `BudgetPanel.tsx` để không phình thêm `ExpensePage.tsx`. Lỗi tải ngân sách không làm hỏng dashboard (ngân sách là phần thêm).

## Plan Change Log

## Review Triage Log

Review `quick` do người build tự rà trong phiên (không có subagent độc lập), đọc toàn bộ diff đối chiếu tiêu chí và ma trận I/O.

| Verdict | Route | Evidence |
|---|---|---|
| medium | patch | `onAlerts` truyền vào `reload` làm callback mới mỗi lần render có thể gây vòng nạp lại; đã giữ qua `useRef` |
| low | defer | Chấm báo ở điều hướng lấy số cảnh báo của tháng đang xem; xem tháng cũ (không có cảnh báo) làm chấm tắt tạm cho đến lần nạp tháng hiện tại. Chấp nhận, ghi lại |
| low | defer | Chưa có kiểm tra bằng mắt trên trình duyệt thật (không có công cụ trình duyệt); cần người chạy `pnpm dev` xem thẻ Ngân sách và băng cảnh báo |

## Design Notes

Mức hiệu lực theo tháng: bảng chỉ có các dòng "từ tháng này trở đi"; dòng `amount` null là bỏ. Đặt cho tháng M ghi đè dòng của chính M; tháng trước M giữ mức cũ. Ẩn cảnh báo lưu theo (tháng, phạm vi, mức) nên lên 100% hay sang tháng mới tự hiện lại, không cần xóa gì. Cảnh báo "vượt" thay "sắp chạm" cùng phạm vi. Phần trăm hiển thị làm tròn xuống số nguyên; so sánh ngưỡng dùng nhân chéo `BigDecimal`, không chia.

## Verification

**Commands:**
- `cd backend && mvn -q verify` -- expected: BUILD SUCCESS (cần Docker)
- `cd frontend && pnpm test && pnpm build` -- expected: xanh

**Manual checks (if no CLI):**
- Chạy compose: đặt ngân sách, ghi khoản đến 80% rồi 100%, ẩn cảnh báo, xem chấm báo.

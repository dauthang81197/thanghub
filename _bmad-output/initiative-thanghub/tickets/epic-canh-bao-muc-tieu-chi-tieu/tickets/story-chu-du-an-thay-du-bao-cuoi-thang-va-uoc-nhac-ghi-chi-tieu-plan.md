---
title: 'Chủ dự án thấy dự báo cuối tháng và được nhắc ghi chi tiêu'
type: feature
ticket: '2'
created: '2026-12-02'
status: done
baseline_revision: '9dd2201ab47255ff0cc9b67c4e84765898bb0235'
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

**Problem:** Ngân sách chỉ báo khi đã sát mức; chủ dự án chưa biết với nhịp chi hiện tại cuối tháng sẽ ra sao, và quên ghi thì không ai nhắc.

**Approach:** Mở rộng API ngân sách trả thêm dự báo cuối tháng (chi đến nay chia ngày hiện tại nhân số ngày của tháng, từ ngày thứ 5) và nhắc ghi chi tiêu (đã từng ghi nhưng 2 ngày liền chưa ghi), tính khi đọc; giao diện hiện dự báo trong thẻ Ngân sách và băng nhắc có nút "Thêm khoản".

## Boundaries & Constraints

**Always:** tính bằng `BigDecimal`, nhân trước chia sau, làm tròn đến đồng; tiền là chuỗi hai chữ số thập phân; "hôm nay" và "ngày ghi" theo giờ Asia/Ho_Chi_Minh, ngày ghi lấy từ `created_at` (lúc ghi) chứ không phải ngày của khoản; dự báo và nhắc chỉ cho tháng hiện tại; chữ chứ không chỉ màu; lỗi tải không hiện số giả.

**Never:** đổi tổng dashboard hay ngưỡng 80%/100% của 6.1; mục tiêu, chi bất thường; email, job nền; dự báo theo từng danh mục.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Dự báo | Ngày 10, chi 3.000.000, tháng 31 ngày | 9.300.000 ₫ trong thẻ Ngân sách | — |
| Làm tròn | Kết quả lẻ đồng | Tròn đến đồng (nửa lên) | — |
| Dự báo vượt | Ngân sách 9.000.000, dự báo 9.300.000 | "Dự báo vượt ngân sách 300.000 ₫" | — |
| Dự báo bằng ngân sách | Bằng đúng mức | Không cảnh báo vượt | — |
| Chưa đặt ngân sách | Có dự báo | Chỉ hiện dự báo | — |
| Chưa đủ ngày | Ngày 1 đến 4, hoặc tháng khác tháng hiện tại | Không có dự báo | — |
| Nhắc ghi | Khoản gần nhất ghi cách hôm nay ≥ 2 ngày (giờ VN) | Băng "Bạn chưa ghi khoản nào trong N ngày." + "Thêm khoản" | — |
| Hết nhắc | Ghi một khoản | Băng biến mất | — |
| Chưa có mốc | Chưa từng ghi khoản; hoặc xem tháng khác | Không nhắc | — |
| Chưa đăng nhập | Không token | — | 401 |
| Tải | 2.000 khoản | Dưới 3 giây | — |

</frozen-after-approval>

## Code Map

- `backend/.../expense/BudgetService.java` -- `View` thêm `forecast`, `reminder`; tính trong `view`
- `backend/.../expense/ExpenseEntryRepository.java` -- thêm `lastCreatedAt()`
- `backend/.../expense/BudgetController.java` -- `BudgetsView` thêm hai trường
- `backend/src/test/.../expense/BudgetForecastIntegrationTest.java` (mới) -- đồng hồ cố định 2026-12-10 12:00 giờ VN
- `frontend/src/{expenseApi.ts,BudgetPanel.tsx,ExpensePage.tsx,styles.css,docs-content.ts}` -- kiểu, dòng dự báo, băng nhắc, tài liệu
- `frontend/src/ExpensePage.test.tsx` -- test dự báo và nhắc

## Tasks & Acceptance

**Execution:**
- [x] Backend: dự báo và nhắc trong `BudgetService`, `ExpenseEntryRepository.lastCreatedAt`, `BudgetController`
- [x] Test backend với đồng hồ cố định: mọi dòng ma trận, 401, 2.000 khoản
- [x] Frontend: kiểu API, dòng dự báo trong `BudgetCard`, băng nhắc có nút "Thêm khoản"
- [x] Test frontend: dự báo, dự báo vượt, không ngân sách, nhắc, không nhắc
- [x] `docs-content.ts`: chuyển dự báo và nhắc ghi sang "Đã có"

**Acceptance Criteria:**
- Given story 6.2 tiêu chí 1–8, when `mvn verify` và `pnpm test && pnpm build`, then xanh và mọi dòng ma trận có test chạy qua

## Implementation Notes

Triển khai trực tiếp (không dùng subagent; story `hitl: false`, rủi ro thấp nên không hỏi duyệt plan). Chạy thật: `mvn verify` 91 test xanh (thêm 9 test trong `BudgetForecastIntegrationTest` dùng đồng hồ cố định, gồm múi giờ Việt Nam ở biên ngày và 2.000 khoản dưới 3 giây); `pnpm test` 40 test xanh (thêm 2), `pnpm build` xanh. Dự báo và nhắc nằm chung API `GET /budgets` (hai trường mới `forecast`, `reminder`) nên không thêm endpoint.

## Plan Change Log

## Review Triage Log

Review `quick` do người build tự rà trong phiên, đối chiếu tiêu chí 1-8 và ma trận I/O.

| Verdict | Route | Evidence |
|---|---|---|
| low | patch | Test chấm báo của 6.1 thỉnh thoảng đỏ vì kiểm tra trước khi ngân sách tải xong; đã chờ bằng `waitFor`, chạy 6 lần đều xanh |
| low | defer | Nhắc ghi tính trên mọi khoản (một người dùng); khi mở nhiều người dùng phải lọc theo người, như các bảng khác |

## Design Notes

Tránh test phụ thuộc ngày chạy: test dự báo và nhắc đổi bean `Clock` sang đồng hồ cố định. "Ngày ghi" dùng `created_at` đổi sang múi giờ VN rồi lấy ngày; khoảng cách = số ngày giữa hôm nay và ngày đó.

## Verification

**Commands:**
- `cd backend && mvn -q verify` -- expected: BUILD SUCCESS (cần Docker)
- `cd frontend && pnpm test && pnpm build` -- expected: xanh

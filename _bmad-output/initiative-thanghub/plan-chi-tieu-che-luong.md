---
title: 'Chi tiêu: nút mắt che số liệu lương, mở bằng mã PIN'
type: feature
ticket: ''
created: '2026-12-04'
status: built
baseline_revision: 'e75b6741bbff70925938aab7d2a632bd5093a0b2'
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

**Problem:** Màn Chi tiêu và trợ lý chat hiện lương và các số suy ra từ lương; người ngồi cạnh nhìn thấy được.

**Approach:** Mặc định che. Nút con mắt trên màn Chi tiêu; mở mắt phải nhập đúng mã PIN, nhắm mắt thì che ngay. Mục đích là che mắt người xung quanh, không phải bảo mật dữ liệu.

## Boundaries & Constraints

**Decisions (chủ dự án, 2026-12-04):** Che lương và mọi số suy ra được lương: tổng thu, chênh lệch, tỷ lệ tiết kiệm, khoản thu, mục tiêu thu nhập, thu ở tab Tổng hợp, cả tab Kế hoạch; tiền chi hằng ngày vẫn hiện. Máy chủ kiểm tra mã, mã nằm trong cấu hình `EXPENSE_PIN`, giá trị ban đầu do chủ dự án đưa. Tự che khi tải lại trang, rời màn Chi tiêu, chuyển sang ứng dụng hay tab khác, hoặc 5 phút không thao tác. Khi đang che, mở chat cũng phải nhập mã.

**Always:** Mã PIN không nằm trong mã nguồn, test, tài liệu hay kế hoạch (repo công khai). Đang che thì số bị che không có trong trang, không chỉ làm mờ. Sai 5 lần thì khóa thử 5 phút.

**Never:** chặn dữ liệu ở API khác; mã hóa dữ liệu; đổi mã trong app; che số chi hằng ngày.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Vào màn Chi tiêu | đang che | Số bị che hiện "••••••"; khoản thu không có trong danh sách, có dòng báo đang ẩn | |
| Mở mắt | đúng mã | Mọi số hiện | Sai mã: báo sai; quá 5 lần: báo đợi |
| Chưa đặt mã | `EXPENSE_PIN` trống | Vẫn che | Báo máy chủ chưa cấu hình mã |
| Việc cần số lương | tab Kế hoạch, Nhập hay Xuất Excel, sửa mục tiêu thu nhập | Hỏi mã trước | Hủy: không mở |
| Ghi khoản thu lúc đang che | lưu thành công | Thông báo không kèm số tiền | |
| Mở chat | đang che | Hỏi mã; đúng mới mở | |
| Đang chụp hay chọn ảnh, file | hộp chọn làm app mất tiêu điểm | Không mất ảnh hay file đang chọn | |
| Tự che | rời màn, đổi tab, 5 phút | Che lại; chat và hộp thoại chứa số ẩn đi | |

</frozen-after-approval>

## Code Map

- `frontend/src/app/App.tsx` -- nơi nối trạng thái che dùng chung; feature không import nhau, phần chung đặt ở `shared/`.
- `features/expense/ExpensePage.tsx` -- tab, hộp thoại Nhập và Xuất, thông báo sau khi lưu.
- `components/dashboard/{Dashboard,StatCards,CategoryTotals,EntryList}.tsx`, `components/budget/IncomeGoalCard.tsx` -- thu, chênh lệch, tỷ lệ.
- `components/report/{MonthTable,MonthChart}.tsx` -- cột, thanh thu và tỷ lệ; `components/plan/` -- cả tab.
- `features/assistant/components/ChatBubble.tsx` -- nút mở chat; panel ẩn vẫn giữ trạng thái.
- backend `core/` -- chưa có phần này; `application.yml`, `.env.example`, `deploy/`, `.github/workflows/ci-cd.yml` -- đưa secret vào máy chủ theo mẫu `DB_RO_PASSWORD`.

## Tasks & Acceptance

**Execution:**
- [x] backend `core/privacy`, cấu hình, secret -- trước tiên mở mắt thông từ nút tới máy chủ; kiểm tra mã, giới hạn thử sai
- [x] `frontend/src/shared/` -- trạng thái che, hộp nhập mã, tự che
- [x] `features/expense/` -- nút mắt và che theo ma trận
- [x] `features/assistant/`, `app/App.tsx` -- chat hỏi mã khi đang che
- [x] test backend và frontend theo ma trận, dùng mã giả
- [x] `docs/decisions/`, `deploy/README.md`, `documentation/content.ts`

**Acceptance Criteria:**
- Given mới tải trang, when xem mọi tab Chi tiêu, then không có số thu hay số suy ra từ thu trong trang.
- Given repo sau thay đổi, when tìm giá trị mã thật, then không có.

## Implementation Notes

- Làm trực tiếp trong worktree `../thanghub-chat` (nhánh `feat/che-luong`).
- Tab Kế hoạch khi đang che hiện thẻ báo có nút nhập mã, chưa gọi dữ liệu; không tự bật hộp mã khi bấm tab.
- Không có `PrivacyProvider` thì không che gì; app bọc provider quanh toàn bộ phần đã đăng nhập.
- Lúc gộp, `main` đã có thẻ "Số dư hiện tại" của phiên khác; số này lớn lên theo lương nên được che và không gọi dữ liệu khi đang che.
- Trần ngày và trần cả kỳ của kế hoạch trên cảnh báo cũng được che, vì suy ra từ lương.

## Plan Change Log

## Review Triage Log

| # | Phát hiện | Mức | Xử lý | Bằng chứng |
|---|-----------|-----|-------|------------|
| 1 | Hộp thêm khoản đang chọn Thu không ẩn khi tự che | medium | patch | Form báo loại đang chọn; có test |
| 2 | Thông báo lưu có thể kèm số tiền nếu app bị rời trong lúc đang lưu | medium | patch | Đọc trạng thái che lúc có trả lời; test ca ghi thu khi đang che |
| 3 | Bấm Hủy trong lúc đang kiểm tra mã vẫn mở | medium | patch | Trả lời của hộp đã đóng bị bỏ; có test |
| 4 | Rời app trong lúc kiểm tra mã không bị che | medium | patch | Theo dõi từ lúc hỏi mã; có test |
| 5 | Hộp mục tiêu thu tự bật lại ở lần mở sau | low | patch | Đóng khi che; có test |
| 6 | Miễn trừ chọn file có thể còn bật sau khi camera trả về | maybe-false | patch | Tắt thêm khi chọn xong, hủy hoặc app hiện lại; cần thử trên điện thoại thật |
| 7 | Thiếu test nhiều dòng ma trận | low | patch | Thêm test báo cáo, trần kế hoạch, hộp thoại, thông báo, chưa cấu hình |

## Design Notes

Máy chủ chỉ trả lời mã đúng hay sai; trạng thái mở chỉ nằm trong bộ nhớ trang. Đếm lần sai trong bộ nhớ máy chủ là đủ cho một người dùng. Chi tiêu và chat dùng chung một trạng thái.

## Verification

**Commands:**
- `cd backend && mvn verify` -- expected: pass
- `cd frontend && pnpm test && pnpm build` -- expected: pass

**Manual checks (if no CLI):**
- Trên điện thoại và máy tính: tải trang, mở mắt, đổi tab, chụp bill trong chat.

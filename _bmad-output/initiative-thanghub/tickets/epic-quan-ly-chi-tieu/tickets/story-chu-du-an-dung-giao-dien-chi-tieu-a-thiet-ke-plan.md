---
title: 'Chủ dự án dùng giao diện chi tiêu đã thiết kế gọn, sáng tối, dùng được trên điện thoại'
type: feature
ticket: '4'
created: '2026-12-02'
status: built
baseline_revision: '53bc2853d9094b0181031232843355e969183094'
route: full
route_source: auto
risk: low
review: quick
review_source: pinned
lenses_ran: [quick-inline]
review_loop_iteration: 0
context:
  - _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md
  - _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md
  - _bmad-output/initiative-thanghub/ux-system-thanghub/mockups/key-dashboard.html
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Giao diện chi tiêu là HTML thô, chưa có khung điều hướng, trạng thái hay giao diện sáng tối; các form nằm cả trang.

**Approach:** Áp `DESIGN.md` và `EXPERIENCE.md` vào code hiện có bằng CSS thuần: token, khung (thanh bên và thanh tab dưới), dashboard, hộp thoại ghi/sửa khoản, tab Danh mục, trạng thái, màn đăng nhập. Không đổi backend, API hay nghiệp vụ.

## Boundaries & Constraints

**Always:** CSS biến theo token trong `DESIGN.md`; sáng tối theo `prefers-color-scheme`; thu chi luôn có nhãn chữ và dấu; không dùng `alert`/`confirm`; giữ chuỗi tiền và logic của 2.1–2.3; mỗi hành vi cũ vẫn có test.

**Never:** thư viện UI hay CSS-in-JS; đổi backend; biểu đồ, cảnh báo, mục tiêu; module Task/Sách/Lịch (chỉ chỗ giữ "Sắp có"); phím tắt ngoài `n`, mũi tên, Esc.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Ghi khoản | Bấm "Thêm khoản", nhập, "Ghi khoản" | Hộp đóng, thông báo ngắn, dashboard cập nhật | Lỗi dưới hộp, hộp giữ mở, dữ liệu giữ |
| Sửa/xóa | Sửa mở hộp có sẵn dữ liệu; Xóa có xác nhận trong dòng | Như 2.3 | 404: "Khoản này không còn nữa…" và nạp lại |
| Tháng trống | Không có khoản | Ba thẻ 0 ₫, "Chưa có khoản nào trong tháng này." + nút thêm | — |
| Đang tải lần đầu | Chưa có summary | Khung xương, không số 0 giả | — |
| Lỗi tải | API lỗi | Băng "Không tải được dữ liệu." + "Thử lại", giữ số cũ mờ | — |
| Điện thoại 390px | Dưới 720px | Thanh tab dưới, nút nổi, hộp thành ngăn kéo, không tràn ngang | — |
| Đăng nhập | Chưa có phiên; `?error` | Màn đăng nhập có nút chính; lỗi hiện alert | — |

</frozen-after-approval>

## Code Map

- `frontend/src/main.tsx`, `index.html` -- nhập `styles.css`; `color-scheme: light dark`
- `frontend/src/App.tsx` -- phiên, đăng xuất; thành khung: thanh bên, thanh tab dưới, tab Tổng quan/Danh mục/Tài khoản; màn đăng nhập
- `frontend/src/ExpensePage.tsx` -- Dashboard, CategoryTotals (thêm %, thanh), EntryForm (chuyển vào Dialog), EntryRow (giữ xác nhận xóa), CategoryForm; thêm skeleton, banner lỗi, toast, nút nổi, phím `n`
- `frontend/src/CategoryManager.tsx` -- giữ logic, đổi bố cục theo thẻ và huy hiệu
- `frontend/src/Dialog.tsx` (mới) -- hộp thoại tự viết: role=dialog, aria-modal, Esc, giữ focus, trả focus
- `frontend/src/styles.css` (mới) -- token sáng/tối, bố cục, thành phần, responsive
- `frontend/src/{App,ExpensePage}.test.tsx` -- test cũ cập nhật khi DOM đổi (mở hộp trước khi nhập); thêm test trạng thái và đóng hộp
- Không đổi: `api.ts`, `expenseApi.ts`, backend

## Tasks & Acceptance

**Execution:**
- [x] `frontend/src/styles.css` + `main.tsx` -- token và thành phần theo `DESIGN.md`, responsive 720px, reduced-motion
- [x] `frontend/src/Dialog.tsx` -- hộp thoại truy cập được
- [x] `frontend/src/App.tsx` -- khung, tab, tài khoản, màn đăng nhập
- [x] `frontend/src/ExpensePage.tsx`, `CategoryManager.tsx` -- dashboard, hộp ghi/sửa, toast, trạng thái, tab Danh mục
- [x] Test frontend -- cập nhật test cũ, thêm: tháng trống, lỗi tải và thử lại, đóng hộp bằng Esc, tab Danh mục, màn đăng nhập
- [ ] (chưa làm được) Chạy thật trên trình duyệt ở 1180px và 390px, sáng và tối, nếu có công cụ chụp

**Acceptance Criteria:**
- Given story 2.4 tiêu chí 1–10, when `pnpm test` và `pnpm build`, then xanh và mọi hành vi 2.1–2.3 còn test
- Given màn 390px, when xem dashboard và hộp ghi, then không tràn ngang, mục chạm 44px

## Implementation Notes

Triển khai trực tiếp (không dùng subagent). `pnpm test` 28 test xanh (22 cũ, 11 cập nhật theo DOM mới, thêm 6 test: Esc và trả focus, phím `n`, lưu và thêm tiếp, chưa có danh mục, lỗi tải và thử lại, khung xương), `pnpm build` xanh. Chưa mở trình duyệt thật (môi trường không có công cụ chụp), nên bố cục sáng/tối và 390px chưa được nhìn bằng mắt. Lệch nhỏ so với thiết kế: Sửa/Xóa trên điện thoại hiện luôn thay vì menu ba chấm; nút trong trạng thái trống là "Thêm khoản đầu tiên"; lỗi trường hiện dưới ô không kèm tên trường.

## Plan Change Log

## Review Triage Log

Review `quick` do người build tự rà (không có subagent độc lập). Không có finding nào còn lại: Enter trong hộp ghi khoản không kích hoạt "Lưu và thêm tiếp" (nút đó là `type=button`); Esc trong ô sửa tên danh mục không đóng hộp khác.

## Design Notes

Hộp thoại tự viết, không dùng thẻ `<dialog>`, vì jsdom chưa chắc hỗ trợ `showModal`. Phần trăm danh mục tính ở giao diện từ chuỗi tiền chỉ để vẽ thanh và nhãn (làm tròn, không dùng để cộng tiền). Tab điều khiển ở `App` để thanh bên và thanh tab dưới dùng chung.

## Verification

**Commands:**
- `cd frontend && pnpm test && pnpm build` -- expected: xanh

**Manual checks (if no CLI):**
- Chạy `pnpm dev` với backend, xem dashboard sáng tối, màn rộng và điện thoại.

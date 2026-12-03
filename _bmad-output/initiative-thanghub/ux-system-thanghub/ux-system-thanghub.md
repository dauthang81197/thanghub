---
title: "ThangHub — System UX Design"
template: ux-system
companions: [DESIGN.md, EXPERIENCE.md]
status: final
created: 2026-12-02
updated: 2026-12-02
sources:
  - ../prd-thanghub/prd-thanghub.md
  - ../arch-spine-thanghub/arch-spine-thanghub.md
  - ../tickets/epic-quan-ly-chi-tieu/epic-quan-ly-chi-tieu.md
---

# ThangHub — System UX Design

## Design brief and foundation
Một người dùng, tiếng Việt, web React + MUI. Máy tính là chính, điện thoại dùng được. Component nền dựng trên MUI (xem docs/decisions). Hợp đồng: [DESIGN.md](DESIGN.md) (token hình ảnh) và [EXPERIENCE.md](EXPERIENCE.md) (hành vi).

## Visual identity and tokens
Gọn, sạch kiểu Notion/Linear. Sáng và tối theo máy. Màu nhấn xanh dương `#1D4ED8` (sáng) / `#7DA7FF` (tối). Thu xanh lục, chi đỏ, luôn kèm chữ. Phông hệ thống, số đều chiều rộng. Tương phản đã tính. Xem [DESIGN.md](DESIGN.md).

## Information architecture
Thanh bên (máy tính) / thanh tab dưới (điện thoại): Chi tiêu (Tổng quan, Danh mục), Tài khoản; Task, Sách, Lịch là chỗ giữ "Sắp có". Xem [EXPERIENCE.md#information-architecture](EXPERIENCE.md#information-architecture).

## Component and state patterns
Thẻ, nút, ô nhập, huy hiệu, thanh tỷ lệ, dòng khoản, hộp thoại; trạng thái trống, tải, lỗi, hết phiên, mất mạng. Xem [DESIGN.md#components](DESIGN.md#components), [EXPERIENCE.md#component-patterns](EXPERIENCE.md#component-patterns), [EXPERIENCE.md#state-patterns](EXPERIENCE.md#state-patterns).

## Interaction and accessibility
Giọng tối giản, không emoji; xác nhận trước khi xóa; phím tắt `n`, mũi tên, Esc. Chỉ mức dễ đọc cơ bản, chưa theo WCAG chính thức. Xem [EXPERIENCE.md#accessibility-floor](EXPERIENCE.md#accessibility-floor).

## Key system flows
Ghi chi, xem và so sánh tháng, sửa nhầm, xóa, dọn danh mục. Xem [EXPERIENCE.md#key-flows](EXPERIENCE.md#key-flows).

## Artifacts and handoffs
- [mockups/key-dashboard.html](mockups/key-dashboard.html): Tổng quan tháng, hộp thoại ghi khoản, trạng thái có dữ liệu/trống/đang tải/lỗi, sáng/tối, máy tính/điện thoại. Hai tài liệu thắng khi mâu thuẫn.
- Chưa có mockup riêng cho tab Danh mục, sửa/xóa tại dòng, màn Đăng nhập; mô tả bằng chữ trong EXPERIENCE.md.

## Open questions
- Mockup chưa được người dùng xem; điều chỉnh sau khi xem. Owner: chủ dự án.
- Tab Danh mục và màn Đăng nhập chưa có mockup; làm ở `ux-epic` nếu cần.
- Cảnh báo và mục tiêu (epic chi tiêu, đang để dành) sẽ cần thêm thành phần khi có PRD.

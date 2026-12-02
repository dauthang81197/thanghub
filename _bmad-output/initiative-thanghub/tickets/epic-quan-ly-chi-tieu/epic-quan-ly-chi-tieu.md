---
type: epic
title: "Chủ dự án ghi thu/chi theo danh mục và xem tổng theo tháng."
parent: initiative-thanghub
covers: [R2]
sources: [_bmad-output/initiative-thanghub/prd-thanghub/prd-thanghub.md]
companions: [_bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md]
after: []
refined: true
risk: medium
status: done
---

# Quản lý chi tiêu

## Description

Chủ dự án ghi thu/chi theo danh mục và xem tổng theo tháng.

## Outcome

Chủ dự án dùng được chuyên mục này hằng ngày.

## Requirements

- R1 (parent R2): Chủ dự án ghi một khoản thu hoặc chi gồm loại, số tiền, ngày, danh mục và ghi chú tùy chọn, rồi thấy nó trong danh sách của tháng.
- R2 (parent R2): Chủ dự án sửa và xóa một khoản đã ghi; tổng của tháng cập nhật theo.
- R3 (parent R2): Chủ dự án tự tạo danh mục từ đầu (không có danh mục sẵn), đổi tên và lưu trữ danh mục; khoản cũ vẫn giữ danh mục đã lưu trữ.
- R4 (parent R2): Dashboard tháng hiện tổng thu, tổng chi, chênh lệch, tổng theo danh mục (tách thu và chi) và danh sách khoản; mở trang là thấy tháng hiện tại, chuyển được sang tháng khác.
- R5 (parent R2, OKR-1): Mỗi khoản lưu thời điểm tạo để đếm được số ngày mỗi tuần có ghi nhận.

## Constraints

- C1 Tiền là `numeric(14,2)` kèm mã tiền tệ, mặc định VND; thời gian lưu UTC; ID là UUID v7; bảng có tiền tố `expense_` (arch-spine, AD-3).
- C2 Module `expense` chỉ phụ thuộc `core`; danh mục nằm ở `core` để task dùng chung (AD-1).
- C3 Mọi API cần xác thực, lỗi theo RFC 9457 (INV-2).
- C4 Tải trang đầu dưới 3 giây (counter-metric của PRD).

## Done when

- Nhập một khoản chi và thấy tổng theo danh mục của tháng trên dashboard.
- Sửa hoặc xóa khoản đó thì tổng của tháng đổi đúng.
- Đếm được từ dữ liệu số ngày/tuần có ghi nhận (đo OKR-1).

## Boundaries

- Không gồm tích hợp ngân hàng tự động; danh mục dùng chung ở core.
- Không gồm đổi tiền tệ, cảnh báo và mục tiêu (xem Notes).
- Touch point: category ở `core` — dùng chung với task; owner: epic-quan-ly-chi-tieu (epic task chỉ dùng lại).

## References

- parent — _bmad-output/initiative-thanghub/initiative-thanghub.md, Requirements R2
- prd — _bmad-output/initiative-thanghub/prd-thanghub/prd-thanghub.md
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md
- Assumption: danh mục không gắn cứng thu hay chi (dùng chung với task); báo cáo theo danh mục tách thu và chi.
- Assumption: ngày khoản do người dùng chọn, mặc định hôm nay; chỉ một đơn vị tiền VND.
- Parked: cảnh báo (ví dụ vượt ngân sách) và mục tiêu (ví dụ ngân sách tháng, tiết kiệm) — người dùng muốn thêm nhưng chưa nói cụ thể; ngoài epic này.
- Decision: 2026-12-02 cảnh báo và mục tiêu chuyển sang epic mới `epic-canh-bao-muc-tieu-chi-tieu` (E06), đã có prd-epic; epic này không làm.
- Decision: 2026-12-02 danh mục tự tạo từ đầu, không seed sẵn.
- Decision: 2026-12-02 bỏ qua offer UX/kiến trúc riêng cho epic (mức hobby); người build chọn bố cục đơn giản, dashboard rõ ràng.
- Decision: 2026-12-02 đóng epic với 4 story 2.1–2.4 đã làm, theo retro accepted-with-open-items ([retrospective](epic-quan-ly-chi-tieu-retrospective.md)); chủ dự án yêu cầu đóng. Done when đạt theo test (tổng theo danh mục, sửa và xóa làm tổng đổi đúng, đếm được ngày ghi theo `created_at`). Cảnh báo và mục tiêu đã làm ở `epic-canh-bao-muc-tieu-chi-tieu` (đã đóng).
- Decision: 2026-12-02 việc còn mở của retro ở lại trong retro, không là story của epic này: A1 xem giao diện thật bằng mắt (chưa làm, đến nay mới có test tự động), A3 hòa giải EXPERIENCE.md với code, A5 tách `ExpensePage.tsx`; riêng A3 và A5 đã được ghi lại ở retro epic 6 (B3, B5).

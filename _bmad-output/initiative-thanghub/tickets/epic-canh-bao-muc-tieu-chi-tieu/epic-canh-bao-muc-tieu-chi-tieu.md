---
type: epic
title: "Chủ dự án đặt ngân sách và mục tiêu, và được báo trong app trước khi chi vượt"
parent: initiative-thanghub
covers: [R6]
sources:
  - _bmad-output/initiative-thanghub/tickets/epic-canh-bao-muc-tieu-chi-tieu/prd-epic-canh-bao-muc-tieu/prd-epic-canh-bao-muc-tieu.md
companions:
  - _bmad-output/initiative-thanghub/tickets/epic-canh-bao-muc-tieu-chi-tieu/prd-epic-canh-bao-muc-tieu/prd-epic-canh-bao-muc-tieu.md
  - _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md
  - _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md
after: []
refined: true
risk: medium
status: done
---

# Cảnh báo và mục tiêu chi tiêu

## Description

Chủ dự án đặt ngân sách chi theo tháng (tổng và theo danh mục), mục tiêu tiết kiệm và thu nhập, và thấy cảnh báo trong app: sắp chạm hoặc vượt ngân sách, dự báo cuối tháng, chi bất thường, nhắc ghi chi tiêu. Xây trên dashboard của epic chi tiêu; cảnh báo tính khi mở app, không có tiến trình nền.

## Outcome

Chủ dự án biết trước khi chi vượt thay vì nhìn lại cuối tháng; cảnh báo và nhắc góp phần giữ OKR-1 (≥5 ngày/tuần có dữ liệu).

## Requirements

- R1 (E06-FR-01, 02, 03): Đặt ngân sách chi cho cả tháng và mức riêng tùy chọn cho từng danh mục; dashboard hiện mức dùng, còn lại và vượt.
- R2 (E06-FR-04, 10, 12): Cảnh báo sắp chạm (80%) và vượt (100%) hiện trong app, có chỉ báo ở điều hướng, ẩn được và hiện lại khi mức đổi hoặc sang tháng mới.
- R3 (E06-FR-05, 06): Dự báo chi cuối tháng và nhắc ghi chi tiêu sau 2 ngày không ghi.
- R4 (E06-FR-08, 09): Mục tiêu tiết kiệm (tự ghi số đã dành) và mục tiêu thu nhập tháng.
- R5 (E06-FR-07): Cảnh báo danh mục chi cao bất thường khi đủ 3 tháng dữ liệu.
- R6 (E06-FR-11): Giao diện và trạng thái đủ theo hệ thống thiết kế.
- R7 (instrumentation): đo OKR-1 và hiệu quả cảnh báo/nhắc từ dữ liệu có sẵn (`created_at`, khoản chi), và dashboard vẫn tải dưới 3 giây với 2.000 khoản.

## Constraints

- C1 Tiền `numeric(14,2)`, VND, chuỗi trong API; thời gian UTC, ngày theo giờ Việt Nam (arch-spine, AD-3).
- C2 Module `expense` chỉ phụ thuộc `core`; danh mục ở `core`; bảng mới tiền tố `expense_` (AD-1, AD-3).
- C3 Mọi API cần xác thực, lỗi RFC 9457 có `field` (INV-2).
- C4 Cảnh báo tính từ dữ liệu khi mở app; không job nền, không email (OQ-2 của PRD cha).
- C5 Thu/chi và cảnh báo luôn có chữ, không chỉ màu ([EXPERIENCE.md](../../ux-system-thanghub/EXPERIENCE.md)).

## Done when

- Đặt ngân sách tháng và ngân sách một danh mục, ghi khoản đến 80% thì dashboard hiện cảnh báo "sắp chạm", đến 100% thì "vượt".
- Từ ngày 5 dashboard hiện dự báo cuối tháng; sau 2 ngày không ghi, mở app thấy nhắc.
- Tạo mục tiêu tiết kiệm, thêm tiền đã dành và thấy phần trăm và số còn thiếu; đặt mục tiêu thu nhập và thấy tiến độ.
- Chi bất thường chỉ hiện khi đủ 3 tháng dữ liệu.
- Dashboard tải dưới 3 giây với 2.000 khoản kèm ngân sách; OKR-1 đọc được từ dữ liệu.

## Boundaries

- Không có: email hoặc thông báo ngoài app, cảnh báo chạy nền, nhiều loại tiền, chia sẻ ngân sách, chuyển dư ngân sách sang tháng sau (E06-OQ-1).
- Touch point: tổng thu/chi và danh sách khoản ở epic-quan-ly-chi-tieu — dùng lại; owner: epic-quan-ly-chi-tieu.
- Touch point: danh mục ở `core` — ngân sách tham chiếu danh mục; owner: epic-quan-ly-chi-tieu.
- Must not change: cách tính tổng của dashboard và các API tiền hiện có.

## References

- parent — _bmad-output/initiative-thanghub/initiative-thanghub.md, Requirements R6
- prd — _bmad-output/initiative-thanghub/tickets/epic-canh-bao-muc-tieu-chi-tieu/prd-epic-canh-bao-muc-tieu/prd-epic-canh-bao-muc-tieu.md
- prd — _bmad-output/initiative-thanghub/prd-thanghub/prd-thanghub.md (E06, OKR-1, INV-2)
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md, EXPERIENCE.md#component-patterns, #state-patterns

## Notes

- Decision: 2026-12-02 làm cả 3 kiểu mục tiêu và cả 4 kiểu cảnh báo trong một epic, dù Sofia/John đề xuất cắt nhỏ; thứ tự story để S4 (chi bất thường) cuối.
- Decision: 2026-12-02 cảnh báo ẩn được; danh mục lưu trữ giữ mức ngân sách riêng; các số 80%, 100%, ngày 5, 1,5 lần, 3 tháng đã duyệt.
- Open question: chuyển dư ngân sách sang tháng sau? Chủ dự án quyết, không chặn (E06-OQ-1).
- Decision: 2026-12-02 đóng epic với 4 story 6.1–6.4 đã làm (retro: accepted-with-open-items, [retrospective](epic-canh-bao-muc-tieu-chi-tieu-retrospective.md)). Mục cuối của Done when và phần đo của R7 ("OKR-1 đọc được từ dữ liệu", "hiệu quả cảnh báo/nhắc") hoãn: tách thành story riêng ở `tickets/backlog` (entry 1, chưa làm). Phần còn lại của R7 (dashboard dưới 3 giây với 2.000 khoản) đã đạt, có test. Chủ dự án quyết khi đóng.
- Decision: 2026-12-02 các việc còn mở của retro (B1 xem giao diện bằng mắt, B3 hòa giải EXPERIENCE.md và DESIGN.md, B4–B6 dọn code và test, B7 cảnh báo bất thường hiện lại khi chi tăng thêm, B8 bài học quy trình) ở lại trong retro, không là story của epic này. Chuyển dư ngân sách sang tháng sau (E06-OQ-1) vẫn mở, không chặn.

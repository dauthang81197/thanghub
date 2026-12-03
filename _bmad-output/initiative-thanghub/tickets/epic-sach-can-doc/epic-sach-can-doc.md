---
type: epic
title: "Chủ dự án thêm sách, đổi trạng thái đọc và ghi chú."
parent: initiative-thanghub
covers: [R4]
sources: [_bmad-output/initiative-thanghub/prd-thanghub/prd-thanghub.md]
companions: [_bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md]
after: []
refined: true
risk: medium
status: done
---

# Thư viện sách cần đọc

## Description

Chủ dự án thêm sách, đổi trạng thái đọc và ghi chú.

## Outcome

Chủ dự án dùng được chuyên mục này hằng ngày.

## Requirements

- R1 (parent R4): Chủ dự án thêm một cuốn sách gồm tên, tác giả (tùy chọn) và trạng thái muốn đọc, đang đọc hoặc đã đọc; mặc định là muốn đọc.
- R2 (parent R4): Chủ dự án đổi trạng thái của sách giữa ba trạng thái theo bất kỳ chiều nào.
- R3 (parent R4): Mỗi sách có một ô ghi chú tự do, sửa được.
- R4 (parent R4): Chủ dự án xem mọi sách trong một danh sách, lọc theo trạng thái (Tất cả, Muốn đọc, Đang đọc, Đã đọc), tìm theo tên, sửa và xóa sách.
- R5 (parent R4, OKR-1): Mỗi sách lưu thời điểm tạo để đếm được số ngày có ghi nhận.

## Constraints

- C1 Bảng có tiền tố `book_`, ID UUID v7, thời gian UTC; module `book` chỉ phụ thuộc `core` (arch-spine AD-1, AD-3).
- C2 Mọi API cần xác thực, lỗi theo RFC 9457 kèm `field` (INV-2).

## Done when

- Thêm sách và đổi trạng thái muốn đọc/đang đọc/đã đọc.
- Ghi chú cho sách còn sau khi tải lại trang; lọc theo trạng thái và tìm theo tên cho kết quả đúng.
- Đếm được từ dữ liệu số ngày có sách mới (đo OKR-1, cùng cách đọc với chi tiêu, xem backlog).

## Boundaries

- Không gồm gợi ý sách hay đồng bộ Goodreads.

## References

- parent — _bmad-output/initiative-thanghub/initiative-thanghub.md, Requirements R4
- prd — _bmad-output/initiative-thanghub/prd-thanghub/prd-thanghub.md
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md
- Decision: 2026-12-02 mức hobby, bỏ qua offer UX/kiến trúc riêng và prd-epic: parent R4 cùng PRD E04 đã đủ, chủ dự án chốt ba điểm sản phẩm (thông tin sách tối thiểu, một ô ghi chú, một danh sách lọc theo trạng thái).
- Decision: 2026-12-02 xóa sách là xóa hẳn có bước xác nhận; tên sách trùng được phép (Assumption chờ chủ dự án phản đối).
- Parked: ngày bắt đầu/đọc xong, đánh giá sao, link, ảnh bìa, nhiều ghi chú theo ngày, giao diện Kanban; ngoài epic này.
- Decision: 2026-12-03 đóng epic với story 3.1 đã làm (commit `ee3ca60`), không chạy retro (epic một story, mức hobby); chủ dự án yêu cầu đóng. R1–R5 đều có test chạy qua (135 test backend, 65 test frontend xanh). Hai mục đầu của `Done when` đạt theo test; mục "đếm được ngày có sách mới" mới chứng minh bằng truy vấn trên `created_at` (có test), việc đọc OKR-1 thuộc story backlog OKR-1, không chặn epic này.
- Decision: 2026-12-03 chưa ai xem giao diện sách trên trình duyệt thật (chỉ có test tự động); chủ dự án nhận việc kiểm tay.

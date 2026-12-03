---
id: 1
type: story
title: "Chủ dự án thêm sách, đổi trạng thái, ghi chú và lọc danh sách"
parent: epic-sach-can-doc
covers: [R1, R2, R3, R4, R5]
after: ["1.1"]
refined: true
hitl: false
risk: low
---

# Chủ dự án thêm sách, đổi trạng thái, ghi chú và lọc danh sách

## Description

Chủ dự án thêm sách, đổi trạng thái muốn đọc/đang đọc/đã đọc, ghi chú cho từng sách, và xem một danh sách lọc theo trạng thái và tìm theo tên.

## Requirements

Phủ R1–R5 của epic.

**Acceptance criteria**

1. Given đã đăng nhập, when thêm sách có tên (tác giả bỏ trống được), then sách hiện trong danh sách với trạng thái Muốn đọc và còn sau khi tải lại trang (R1).
2. Given thêm sách, when chọn sẵn trạng thái Đang đọc hoặc Đã đọc, then sách có đúng trạng thái đó (R1).
3. Given tên trống hoặc chỉ toàn khoảng trắng, hoặc trạng thái lạ, when lưu, then không lưu và lỗi nêu đúng trường (`field`) (R1).
4. Given một sách, when đổi từ Muốn đọc sang Đang đọc, sang Đã đọc rồi quay lại Muốn đọc, then mỗi lần danh sách hiện đúng trạng thái mới và còn sau khi tải lại (R2).
5. Given một sách, when nhập hoặc sửa ghi chú rồi lưu, then ghi chú còn sau khi tải lại; xóa trắng ghi chú thì sách không còn ghi chú (R3).
6. Given nhiều sách ở ba trạng thái, when chọn bộ lọc Muốn đọc, Đang đọc hoặc Đã đọc, then chỉ hiện sách của trạng thái đó; Tất cả hiện đủ (R4).
7. Given nhiều sách, when gõ một phần tên (không phân biệt hoa thường), then chỉ hiện sách có tên chứa chuỗi đó; kết hợp được với bộ lọc trạng thái (R4).
8. Given danh sách rỗng hoặc bộ lọc không có kết quả, when xem, then có thông báo rõ chưa có sách, không lỗi (R4).
9. Given một sách, when sửa tên hoặc tác giả, then danh sách đổi theo; when xóa và xác nhận, then sách biến mất và không hiện lại sau khi tải; hủy ở bước xác nhận thì sách giữ nguyên (R4).
10. Given sách đã bị xóa, when sửa hoặc xóa lại, then báo sách không còn (404) và giao diện nạp lại danh sách (R4).
11. Given hai sách trùng tên, when thêm, then cả hai được lưu (trùng tên được phép) (R1).
12. Given sách tạo vào các ngày khác nhau, when đếm ngày có sách mới theo thời điểm tạo, then ra đúng số ngày (R5, OKR-1).
13. Given chưa đăng nhập, when gọi API sách, then 401 theo RFC 9457 (INV-2).
14. Given 500 sách, when mở danh sách, then hiện đủ dưới 3 giây (counter-metric của PRD).

## Boundaries

- Không có ngày bắt đầu/đọc xong, đánh giá, link, ảnh bìa, nhiều ghi chú, Kanban (epic Parked).
- Không đổi code chi tiêu, đăng nhập, danh mục dùng chung.
- Module `book` chỉ phụ thuộc `core`; bảng tiền tố `book_` (AD-1, AD-3).
- Hoàn thành thì thêm mục "Sách" vào `/documentation` (quy ước dự án).

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-sach-can-doc/epic-sach-can-doc.md, Requirements R1–R5
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md, AD-1, AD-3

## Notes

- Decision: 2026-12-02 chia 1 story cho cả epic (hành trình nhỏ, kiểm chứng một lần), do chủ dự án chọn.
- Assumption: xóa sách là xóa hẳn có xác nhận; trùng tên được phép; chủ dự án chưa phản đối.
- Assumption: bố cục theo ux-system hiện có (sáng/tối, dùng được trên điện thoại), không có thiết kế riêng cho epic này (mức hobby).

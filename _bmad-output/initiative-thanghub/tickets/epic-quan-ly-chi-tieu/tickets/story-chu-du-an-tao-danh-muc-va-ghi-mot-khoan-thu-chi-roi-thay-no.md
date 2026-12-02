---
id: 1
type: story
title: "Chủ dự án tạo danh mục và ghi một khoản thu/chi rồi thấy nó trong danh sách tháng"
parent: epic-quan-ly-chi-tieu
covers: [R1, R3, R5]
after: ['1.1']
refined: true
hitl: false
risk: medium
---

# Chủ dự án tạo danh mục và ghi một khoản thu/chi rồi thấy nó trong danh sách tháng

## Description

Dựng module chi tiêu và danh mục dùng chung ở `core`. Chủ dự án tạo danh mục, ghi khoản thu hoặc chi và thấy các khoản trong tháng. Đây là story đầu tiên của epic, nên mang theo khung module và các bảng đầu tiên.

## Requirements

1. **Tạo danh mục** (R3)
   **Given** đã đăng nhập và chưa có danh mục nào
   **When** tạo danh mục "Ăn uống"
   **Then** danh mục hiện trong danh sách danh mục và còn sau khi tải lại trang
   **And** tên trống, hoặc trùng một danh mục có sẵn (không phân biệt hoa thường), bị từ chối với thông báo rõ ràng và không tạo gì

2. **Ghi một khoản chi** (R1)
   **Given** có danh mục "Ăn uống"
   **When** ghi khoản loại chi, số tiền 50.000, ngày 2026-12-02, danh mục "Ăn uống", ghi chú "phở"
   **Then** khoản hiện trong danh sách của tháng 12/2026 với đúng loại, số tiền, ngày, danh mục và ghi chú
   **And** khoản còn sau khi tải lại trang

3. **Ghi một khoản thu và ngày mặc định** (R1)
   **Given** có một danh mục
   **When** ghi khoản loại thu mà không chọn ngày
   **Then** ngày là hôm nay theo giờ Asia/Ho_Chi_Minh và khoản hiện trong danh sách tháng hiện tại với loại thu

4. **Dữ liệu không hợp lệ bị từ chối** (R1)
   **Given** form ghi khoản
   **When** gửi số tiền bằng 0, âm, không phải số, hoặc vượt `numeric(14,2)`; hoặc thiếu danh mục; hoặc danh mục không tồn tại; hoặc ngày sai định dạng
   **Then** không có khoản nào được lưu, API trả lỗi 4xx theo Problem Details và giao diện nói rõ trường nào sai

5. **Số tiền không bị sai số** (R1, C1)
   **Given** ghi hai khoản chi 0,10 và 0,20 cùng danh mục
   **When** xem lại từng khoản
   **Then** mỗi khoản hiện đúng số đã nhập, không làm tròn hay lệch kiểu số thực

6. **Danh sách theo tháng** (R1)
   **Given** có khoản ở tháng này và tháng trước
   **When** mở danh sách của tháng này
   **Then** chỉ có khoản của tháng này, ngày mới nhất ở trên
   **And** khoản ngày cuối tháng và ngày đầu tháng sau rơi đúng tháng của mình

7. **API cần xác thực** (R1, C3)
   **Given** chưa đăng nhập
   **When** gọi API danh mục hoặc khoản không có token
   **Then** nhận 401 theo Problem Details

8. **Thời điểm tạo phục vụ đo OKR-1** (R5)
   **Given** đã ghi khoản vào các ngày khác nhau trong một tuần
   **When** chạy một truy vấn đếm số ngày có khoản được tạo trong tuần đó
   **Then** ra đúng số ngày, dựa trên thời điểm tạo UTC lưu cùng mỗi khoản (không dựa vào ngày chủ dự án chọn cho khoản)

9. **Khung module dùng được** (C1, C2)
   **Given** repo sau story
   **When** chạy build và test backend và frontend
   **Then** thành công, kể cả test ArchUnit (module `expense` chỉ phụ thuộc `core`) và Flyway tạo bảng trên PostgreSQL 16 thật
   **And** bảng khoản có tiền tố `expense_`, bảng danh mục ở `core` có tiền tố `core_`

## Boundaries

- Thuộc story 2.2: dashboard tổng thu, chi và theo danh mục, chuyển tháng.
- Thuộc story 2.3: sửa, xóa khoản; đổi tên, lưu trữ danh mục.
- Không có: đổi tiền tệ, nhiều đơn vị tiền, ngân sách, cảnh báo, mục tiêu.
- Must not change: đăng nhập và các API xác thực của story 1.1; ranh giới module ở arch-spine.

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-quan-ly-chi-tieu/epic-quan-ly-chi-tieu.md, Requirements R1, R3, R5, Constraints C1-C4
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md (AD-1, AD-3, quy ước tiền, thời gian, lỗi API)

## Notes

- Chưa có UX riêng (mức hobby, đã ghi Decision ở epic): người build chọn bố cục đơn giản, rõ ràng; thu và chi phân biệt bằng nhãn chữ, không chỉ bằng màu.
- Assumption: danh mục không gắn cứng thu hay chi; một danh mục dùng được cho cả hai loại.

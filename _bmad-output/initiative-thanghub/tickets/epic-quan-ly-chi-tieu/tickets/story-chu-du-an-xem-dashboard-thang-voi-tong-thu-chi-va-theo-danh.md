---
id: 2
type: story
title: "Chủ dự án xem dashboard tháng với tổng thu, chi và theo danh mục"
parent: epic-quan-ly-chi-tieu
covers: [R4]
after: [1]
refined: true
hitl: false
risk: medium
---

# Chủ dự án xem dashboard tháng với tổng thu, chi và theo danh mục

## Description

Một trang dashboard cho tháng đang xem: tổng thu, tổng chi, chênh lệch, tổng theo danh mục và danh sách khoản. Mở trang là thấy tháng hiện tại, chuyển được sang tháng khác.

## Requirements

1. **Tổng thu, tổng chi, chênh lệch** (R4)
   **Given** tháng 12/2026 có hai khoản thu 6.000.000 và 4.000.000, hai khoản chi 3.000.000 và 2.000.000
   **When** mở dashboard của tháng đó
   **Then** hiện tổng thu 10.000.000, tổng chi 5.000.000 và chênh lệch +5.000.000
   **And** khi chi lớn hơn thu, chênh lệch hiện là số âm

2. **Tổng theo danh mục, tách thu và chi** (R4)
   **Given** chi "Ăn uống" hai khoản 30.000 và 70.000, chi "Đi lại" 50.000, thu "Lương" 10.000.000, tất cả trong tháng đang xem
   **When** mở dashboard
   **Then** phần chi hiện "Ăn uống" 100.000 và "Đi lại" 50.000, danh mục lớn hơn ở trên
   **And** phần thu hiện "Lương" 10.000.000 tách riêng khỏi phần chi

3. **Mặc định là tháng hiện tại** (R4)
   **Given** đã đăng nhập
   **When** mở dashboard mà không chọn tháng
   **Then** hiện tháng hiện tại theo giờ Asia/Ho_Chi_Minh, nêu rõ tháng và năm

4. **Chuyển tháng** (R4)
   **Given** có khoản ở tháng này và tháng trước
   **When** chuyển sang tháng trước, rồi tháng sau
   **Then** tổng, phần theo danh mục và danh sách đều đổi theo đúng tháng đang chọn
   **And** khoản ngày cuối tháng không bị tính sang tháng kế

5. **Danh sách khoản của tháng ngay trên dashboard** (R4)
   **Given** tháng đang xem có các khoản
   **When** mở dashboard
   **Then** danh sách hiện loại, số tiền, ngày, danh mục, ghi chú của từng khoản, ngày mới nhất ở trên

6. **Tháng chưa có khoản** (R4)
   **Given** một tháng không có khoản nào
   **When** xem tháng đó
   **Then** các tổng hiện 0, có thông báo chưa có khoản nào và không có lỗi

7. **Cộng tiền không sai số** (R4, C1)
   **Given** các khoản 0,10, 0,20 và 0,30 cùng loại chi
   **When** xem tổng chi
   **Then** hiện đúng 0,60

8. **Đọc dễ, không chỉ bằng màu** (R4)
   **Given** dashboard có cả thu và chi
   **When** nhìn trang
   **Then** thu và chi phân biệt bằng nhãn chữ, số tiền có dấu phân cách hàng nghìn và đơn vị VND

9. **Tải nhanh** (R4, C4)
   **Given** tháng có 2.000 khoản
   **When** mở dashboard trên môi trường local
   **Then** tổng và danh sách hiển thị đủ trong dưới 3 giây kể từ lúc mở trang

10. **API cần xác thực** (R4, C3)
    **Given** chưa đăng nhập
    **When** gọi API dashboard không có token
    **Then** nhận 401 theo Problem Details

## Boundaries

- Thuộc story 2.1: tạo danh mục, ghi khoản, danh sách tháng cơ bản.
- Thuộc story 2.3: sửa, xóa khoản; đổi tên, lưu trữ danh mục.
- Không có: biểu đồ phức tạp, so sánh nhiều tháng, ngân sách, cảnh báo, mục tiêu, xuất file.
- Must not change: cách lưu khoản và danh mục của story 2.1.

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-quan-ly-chi-tieu/epic-quan-ly-chi-tieu.md, Requirements R4, Constraints C1-C4
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md (AD-1, AD-3, quy ước tiền, thời gian, lỗi API)

## Notes

- Chưa có UX riêng (mức hobby, đã ghi Decision ở epic): người build chọn bố cục đơn giản, rõ ràng; thu và chi phân biệt bằng nhãn chữ, không chỉ bằng màu.
- Assumption: "dashboard rõ ràng" nghĩa là một trang đọc nhanh bằng số và danh sách; biểu đồ không bắt buộc.

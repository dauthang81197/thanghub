---
id: 3
type: story
title: "Chủ dự án sửa, xóa khoản và đổi tên, lưu trữ danh mục"
parent: epic-quan-ly-chi-tieu
covers: [R2, R3]
after: [1]
refined: true
hitl: false
risk: low
---

# Chủ dự án sửa, xóa khoản và đổi tên, lưu trữ danh mục

## Description

Chủ dự án sửa hoặc xóa khoản đã ghi, đổi tên và lưu trữ danh mục mà không mất khoản cũ. Tổng của tháng luôn khớp với các khoản hiện có.

## Requirements

1. **Sửa một khoản** (R2)
   **Given** khoản chi 50.000 thuộc "Ăn uống"
   **When** sửa thành 80.000 và đổi sang danh mục "Đi lại"
   **Then** danh sách và dashboard tháng đó hiện số mới và danh mục mới
   **And** tổng "Ăn uống" giảm 50.000, tổng "Đi lại" tăng 80.000, tổng chi tháng tăng 30.000

2. **Sửa ngày sang tháng khác** (R2)
   **Given** một khoản ở tháng này
   **When** đổi ngày sang tháng trước
   **Then** khoản biến khỏi tháng này và xuất hiện ở tháng trước, tổng của cả hai tháng cập nhật đúng

3. **Sửa với dữ liệu sai bị từ chối** (R2)
   **Given** một khoản đang sửa
   **When** lưu số tiền không hợp lệ, thiếu danh mục, hoặc danh mục đã lưu trữ
   **Then** khoản giữ nguyên giá trị cũ, API trả lỗi 4xx theo Problem Details và giao diện nêu rõ trường sai

4. **Xóa một khoản có xác nhận** (R2)
   **Given** một khoản chi
   **When** chọn xóa rồi xác nhận
   **Then** khoản biến khỏi danh sách và tổng tháng giảm đúng số tiền của nó
   **And** khoản không xuất hiện lại sau khi tải trang

5. **Hủy xóa** (R2)
   **Given** bước xác nhận xóa đang mở
   **When** chọn hủy
   **Then** khoản còn nguyên và tổng không đổi

6. **Khoản không còn tồn tại** (R2)
   **Given** một khoản đã bị xóa (ví dụ ở tab khác)
   **When** sửa hoặc xóa lại khoản đó
   **Then** API trả 404 theo Problem Details và giao diện báo khoản không còn, không bị lỗi trắng trang

7. **Đổi tên danh mục** (R3)
   **Given** "Ăn uống" đã có khoản
   **When** đổi tên thành "Ăn ngoài"
   **Then** mọi khoản cũ và dashboard hiện tên mới
   **And** đổi sang tên đã có (không phân biệt hoa thường) hoặc tên trống bị từ chối

8. **Lưu trữ danh mục** (R3)
   **Given** "Ăn uống" đã có khoản
   **When** lưu trữ danh mục đó
   **Then** nó không còn trong lựa chọn khi ghi khoản mới
   **And** các khoản cũ vẫn hiện với tên đó và dashboard vẫn tính tổng của nó
   **And** ghi khoản mới vào danh mục đã lưu trữ bằng API bị từ chối

9. **Bỏ lưu trữ** (R3)
   **Given** một danh mục đã lưu trữ
   **When** bỏ lưu trữ
   **Then** nó lại có trong lựa chọn khi ghi khoản mới

10. **API cần xác thực** (R2, R3, C3)
    **Given** chưa đăng nhập
    **When** gọi API sửa, xóa khoản hoặc đổi tên, lưu trữ danh mục không có token
    **Then** nhận 401 theo Problem Details

## Boundaries

- Thuộc story 2.1 và 2.2: tạo danh mục, ghi khoản, dashboard; chỉ đổi những phần cần để sửa và xóa.
- Không có: xóa danh mục (chỉ lưu trữ), hoàn tác sau khi xóa khoản, lịch sử thay đổi.
- Must not change: cách tính tổng của dashboard ở story 2.2, chỉ cần số đúng sau khi sửa hoặc xóa.

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-quan-ly-chi-tieu/epic-quan-ly-chi-tieu.md, Requirements R2, R3, Constraints C1-C4
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md (AD-1, AD-3, quy ước tiền, thời gian, lỗi API)

## Notes

- Chưa có UX riêng (mức hobby, đã ghi Decision ở epic): người build chọn bố cục đơn giản, rõ ràng; thu và chi phân biệt bằng nhãn chữ, không chỉ bằng màu.
- Assumption: xóa khoản là xóa hẳn, có bước xác nhận, không khôi phục được.
- Assumption: bỏ lưu trữ được thêm để tránh ngõ cụt khi lưu trữ nhầm; nếu không cần, bỏ tiêu chí 9.

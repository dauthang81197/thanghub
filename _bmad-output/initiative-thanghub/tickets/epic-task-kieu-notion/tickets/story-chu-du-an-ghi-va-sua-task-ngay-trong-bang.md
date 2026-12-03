---
id: 1
type: story
title: "Chủ dự án ghi và sửa task ngay trong bảng"
parent: epic-task-kieu-notion
covers: [R1, R9]
after: ['1.1']
refined: true
hitl: false
risk: medium
---

# Chủ dự án ghi và sửa task ngay trong bảng

## Description

Chủ dự án tạo, sửa tại chỗ và xóa task trong bảng với các cột như ảnh, dùng được trên máy tính và điện thoại. Đây là nền của epic: giá trị cột chọn lưu thành dữ liệu để story sau sửa được.

## Requirements

1. **Mở mục Task** (R1)
   **Given** đã đăng nhập và chưa có task nào
   **When** mở mục "Task" trên thanh bên
   **Then** mục "Task" không còn nằm ở "Sắp có", và trang hiện lời mời tạo task đầu tiên với nút "New"
2. **Tạo task** (R1)
   **Given** đang ở bảng task
   **When** bấm "New"
   **Then** một dòng mới hiện ở cuối bảng với Status "Not started", các ô khác trống, con trỏ ở ô Task name
   **And** để trống tên vẫn giữ được task, và tải lại trang task vẫn còn đúng chỗ
3. **Cột của bảng** (R1)
   **Given** bảng trên máy tính
   **When** nhìn tiêu đề cột
   **Then** có đủ theo thứ tự: Task name, Status, Tags, Start date, Due date, Priority, Task type, Description, Effort level
4. **Sửa tại chỗ chữ** (R1)
   **Given** một task
   **When** sửa Task name hoặc Description ngay trong ô rồi Enter hoặc rời ô
   **Then** giá trị được lưu và còn sau khi tải lại; Esc bỏ thay đổi đang gõ
5. **Chọn giá trị** (R1)
   **Given** một task
   **When** chọn Status (Not started, In progress, Done), Priority (Low, Medium, High) hoặc Effort level (Small, Medium, Large)
   **Then** ô hiện nhãn có màu cùng chữ và được lưu; Priority và Effort level bỏ trống lại được, Status thì luôn có
6. **Tags và Task type** (R1)
   **Given** một task
   **When** gán Tags (nhiều giá trị) hoặc Task type (một giá trị; có sẵn "Feature request"), kể cả gõ một tên chưa có
   **Then** tên mới được tạo với màu tự gán, gán cho task, và chọn lại được ở task khác
   **And** gõ trùng tên đã có (khác hoa thường) thì dùng giá trị cũ, không tạo thêm; gỡ khỏi task được
7. **Ngày** (R1)
   **Given** một task
   **When** đặt Start date hoặc Due date, có hoặc không có giờ
   **Then** hiện dạng 25/04/2026 hoặc 25/04/2026 09:00 theo giờ Việt Nam, đúng như đã nhập sau khi tải lại; xóa ngày được
8. **Xóa** (R1, R9)
   **Given** một task
   **When** bấm xóa
   **Then** app hỏi xác nhận trong trang; Hủy thì không đổi, xác nhận thì task mất khỏi bảng và không khôi phục được
   **And** số ngày có task mới đếm từ dữ liệu không giảm
9. **Điện thoại: danh sách** (R1)
   **Given** màn rộng dưới 720px
   **When** mở mục Task
   **Then** mỗi task là một thẻ gọn có tên, Status, Due date và Priority, không cuộn ngang; bấm thẻ mở hộp sửa đủ mọi cột, và tạo, xóa được
10. **Điện thoại: thanh tab** (R1)
    **Given** màn rộng dưới 720px
    **When** nhìn thanh tab đáy
    **Then** còn năm mục: Chi tiêu, Task, Sách, Lịch, Tài khoản
    **And** Danh mục và Mục tiêu mở được từ tab trong trang Chi tiêu, và mục Chi tiêu vẫn sáng khi đang ở đó
11. **Lỗi** (R1)
    **Given** một thay đổi bị từ chối hoặc không gửi được, hay task đã bị xóa ở nơi khác
    **When** lưu thay đổi đó
    **Then** app báo lý do bằng lời thường, ô trở về giá trị đang lưu; task đã mất thì nạp lại bảng
    **And** Task name tối đa 300 ký tự, Description tối đa 5000, tên giá trị tối đa 50; quá dài thì báo đúng ô và không lưu
12. **Đếm ngày ghi nhận** (R9)
    **Given** task được tạo vào ba ngày khác nhau
    **When** đếm từ dữ liệu số ngày có task mới
    **Then** được ba, kể cả khi một task trong đó đã bị xóa
13. **Tốc độ và tài liệu** (R1)
    **Given** 500 task
    **When** mở mục Task
    **Then** bảng hiện dưới 3 giây
    **And** trang `/documentation` có mục Task mô tả các thao tác trên

## Boundaries

- Chưa có: đổi tên, đổi màu, xóa giá trị, sửa danh sách Status, cột tự thêm, ẩn/hiện cột (story 2); lọc, sắp xếp, tìm, board (story 3); nhắc hạn (story 4); task trên trang Lịch (story 5).
- Không đổi: chức năng Chi tiêu, Danh mục, Mục tiêu trên máy tính và điện thoại ngoài cách đi tới chúng trên thanh tab; cảnh báo chi tiêu trên thanh điều hướng vẫn thấy được.
- Giá trị của task không dùng chung với danh mục thu chi.

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-task-kieu-notion/epic-task-kieu-notion.md
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md

## Notes

- Rủi ro vừa: module mới, nhưng đổi thanh tab điện thoại của phần chi tiêu đang dùng, và cách lưu giá trị cột quyết định story 2.
- Decision: 2026-12-03 điện thoại xem danh sách thẻ; thanh tab gộp Danh mục và Mục tiêu vào Chi tiêu.
- Decision: 2026-12-03 gõ tên mới là tạo Tags hoặc Task type ngay trong story này.
- Decision: 2026-12-03 task mới ở cuối bảng; xóa có xác nhận và không khôi phục.
- Decision: 2026-12-03 Start date muộn hơn Due date vẫn lưu, không chặn.
- Decision: 2026-12-03 giới hạn độ dài: tên task 300, Description 5000, tên giá trị 50 ký tự.
- Decision: 2026-12-03 thanh tab mới thay danh sách tab và dòng Task "Sắp có" đang ghi trong EXPERIENCE.md; cập nhật file đó khi build.

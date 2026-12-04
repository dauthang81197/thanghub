---
id: 2
type: story
title: "Chủ dự án tự sửa giá trị của các cột chọn"
parent: epic-task-kieu-notion
covers: [R2]
after: [1]
refined: true
hitl: false
risk: high
---

# Chủ dự án tự sửa giá trị của các cột chọn

## Description

Chủ dự án thêm, đổi tên, đổi màu, sắp thứ tự và xóa giá trị của mọi cột chọn kể cả Status; trạng thái được đánh dấu xong là thứ story nhắc hạn và trang Lịch dựa vào.

## Requirements

1. **Mở menu của cột** (R2)
   **Given** bảng task trên máy tính
   **When** bấm tiêu đề cột Status, Tags, Priority, Task type hoặc Effort level
   **Then** menu của cột đó hiện mọi giá trị đúng thứ tự, mỗi giá trị có tên và màu, kèm các thao tác thêm, đổi tên, đổi màu, chuyển lên, chuyển xuống và xóa
2. **Thêm giá trị** (R2)
   **Given** menu của một cột chọn
   **When** thêm một tên chưa có
   **Then** giá trị mới đứng cuối, có màu tự gán, chọn được ngay trong ô và còn sau khi tải lại
   **And** tên trùng trong cùng cột (khác hoa thường hay thừa khoảng trắng) thì báo đã có và không tạo thêm
3. **Đổi tên và màu** (R2)
   **Given** một giá trị đang có task dùng
   **When** đổi tên hoặc chọn màu khác (xám, tím, lam, lục, hổ phách, hồng)
   **Then** mọi task dùng nó hiện tên và màu mới, còn sau khi tải lại
   **And** đổi sang tên của giá trị khác trong cùng cột thì bị từ chối; chỉ đổi chữ hoa thường thì được
4. **Thứ tự và mặc định** (R2; R1 về trạng thái của task mới)
   **Given** cột Status có "Review"
   **When** chuyển "Review" lên đầu bằng nút lên
   **Then** menu và ô chọn theo thứ tự mới, "Review" được ghi là mặc định, task tạo sau đó nhận "Review", task cũ không đổi
5. **Trạng thái xong** (R2)
   **Given** menu của cột Status, ban đầu chỉ "Done" được đánh dấu xong
   **When** đánh dấu hoặc bỏ dấu xong trên các trạng thái
   **Then** nhiều trạng thái hoặc không trạng thái nào mang dấu được; dấu hiện bằng chữ "Xong" và còn sau khi tải lại
6. **Xóa giá trị không ai dùng** (R2)
   **Given** một giá trị không task nào dùng
   **When** bấm xóa
   **Then** app hỏi xác nhận trong trang; Hủy thì không đổi, xác nhận thì giá trị mất khỏi menu và ô chọn
7. **Xóa trạng thái đang dùng** (R2)
   **Given** một trạng thái đang có 3 task dùng
   **When** bấm xóa
   **Then** app cho biết có 3 task và bắt chọn một trạng thái khác trước khi xác nhận được
   **And** xác nhận thì cả 3 task chuyển sang trạng thái đã chọn và trạng thái cũ mất; Hủy thì không đổi gì
8. **Xóa giá trị đang dùng ở cột được để trống** (R2)
   **Given** một giá trị Priority, Effort level, Task type hoặc Tags đang có task dùng
   **When** xóa nó
   **Then** app cho biết số task và bắt chọn một giá trị khác hoặc "Để trống"
   **And** chọn giá trị khác thì các task đó nhận giá trị ấy (Tags: tag mới thay tag cũ, tag khác giữ nguyên, không bị lặp); chọn "Để trống" thì ô trống (Tags: chỉ gỡ tag bị xóa)
9. **Giới hạn khi xóa** (R2)
   **Given** cột Status chỉ còn một trạng thái
   **When** tìm cách xóa nó
   **Then** không xóa được và app nói lý do; các cột khác xóa hết giá trị được, rồi thêm lại được
10. **Điện thoại** (R2)
    **Given** màn rộng dưới 720px
    **When** bấm nút "Cột" trên trang Task rồi chọn một cột chọn
    **Then** làm được mọi thao tác ở tiêu chí 2 đến 9, không cuộn ngang
11. **Lỗi** (R2)
    **Given** một thay đổi bị từ chối hoặc không gửi được, hay giá trị đang sửa, hoặc giá trị thay thế, đã bị xóa ở nơi khác
    **When** lưu thay đổi đó
    **Then** app báo lý do bằng lời thường và hiện lại đúng dữ liệu đang lưu
    **And** tên trống hoặc quá 50 ký tự thì báo đúng ô; xóa kèm thay thế hoặc đổi hết mọi task và xóa giá trị, hoặc không đổi gì
12. **Giữ dữ liệu và tài liệu** (R2)
    **Given** task đã ghi trước khi có story này, và 500 task cùng dùng một giá trị
    **When** triển khai, rồi xóa giá trị đó kèm thay thế
    **Then** task cũ giữ nguyên giá trị; việc thay xong dưới 3 giây; giá trị khởi đầu đã đổi tên hoặc xóa không tự quay lại khi app khởi động lại
    **And** trang `/documentation` mô tả các thao tác trên

## Boundaries

- Chưa có: cột tự thêm, ẩn/hiện cột (story 6); lọc, sắp xếp task, tìm, board (story 3); nhắc hạn (story 4); gạch ngang task xong trên trang Lịch (story 5). Dấu "Xong" ở story này chỉ được lưu và hiển thị trong menu.
- Không đổi tên, không xóa được bản thân cột có sẵn; không kéo thả giá trị; không hoàn tác sau khi xóa.
- Không đổi: ghi, sửa, xóa task như story 1, kể cả gõ tên mới để tạo Tags và Task type ngay trong ô.
- Giá trị của task không dùng chung với danh mục thu chi.

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-task-kieu-notion/epic-task-kieu-notion.md
- sibling — _bmad-output/initiative-thanghub/tickets/epic-task-kieu-notion/tickets/story-chu-du-an-ghi-va-sua-task-ngay-trong-bang.md
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md

## Notes

- Rủi ro cao: một lần xóa đổi nhiều task cùng lúc và không hoàn tác được; dữ liệu task đang chạy trên production.
- Kiểm thêm ngoài tiêu chí: trước khi build xong, đếm số task theo từng giá trị trước và sau một lần xóa kèm thay thế trên dữ liệu mẫu; tổng số task và số tag của các task không liên quan không đổi.
- Decision: 2026-12-04 sửa giá trị bằng cách bấm tiêu đề cột; điện thoại có nút "Cột" trên trang Task.
- Decision: 2026-12-04 nhiều trạng thái tính là xong được; task mới nhận trạng thái đứng đầu; đổi thứ tự bằng nút lên, xuống.
- Decision: 2026-12-04 cột được để trống thì chọn "Để trống" làm thay thế được.
- Decision: 2026-12-04 Đổi sang tên đã có trong cùng cột bị từ chối, không gộp hai giá trị; muốn gộp thì xóa một giá trị và chọn giá trị kia thay thế.
- Decision: 2026-12-04 Status luôn còn ít nhất một trạng thái, vì task nào cũng phải có trạng thái.
- Decision: 2026-12-04 Màu chọn được là sáu màu đang dùng; không có đỏ (DESIGN.md).

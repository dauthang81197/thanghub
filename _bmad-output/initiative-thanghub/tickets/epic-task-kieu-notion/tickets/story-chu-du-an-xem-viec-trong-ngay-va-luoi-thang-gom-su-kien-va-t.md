---
id: 5
type: story
title: "Chủ dự án xem việc trong ngày và lưới tháng gồm sự kiện và task"
parent: epic-task-kieu-notion
covers: [R7, R8, R10]
after: [2, '4.2']
refined: true
hitl: false
risk: medium
---

# Chủ dự án xem việc trong ngày và lưới tháng gồm sự kiện và task

## Description

Trang Lịch thành lưới tháng kiểu Google Calendar hiện cả sự kiện và task, tóm tắt việc hôm nay và quá hạn, tạo sự kiện hoặc task từ một ngày, bấm task thì sang module Task.

## Requirements

1. **Lưới tháng** (R8, R10)
   **Given** đã đăng nhập
   **When** mở mục "Lịch"
   **Then** thấy lưới tháng hiện tại, tuần bắt đầu thứ Hai, hôm nay được đánh dấu; có nút tháng trước, tháng sau và "Hôm nay"
2. **Sự kiện trên lưới** (R8)
   **Given** sự kiện một lần và sự kiện lặp, ở tháng này, tháng đã qua và tháng sau
   **When** xem các tháng đó
   **Then** mỗi lần diễn ra nằm đúng ngày kèm giờ và tên, theo giờ Việt Nam; sự kiện lặp không hiện trước ngày bắt đầu
3. **Task trên lưới** (R7)
   **Given** task có Due date, task chỉ có Start date, task không ngày, và task ở trạng thái đánh dấu "Xong"
   **When** xem tháng
   **Then** task nằm ở Due date (không có thì Start date), có giờ thì hiện giờ; task không ngày không hiện; task xong bị gạch ngang
   **And** task và sự kiện phân biệt được mà không chỉ nhờ màu
4. **Ngày nhiều việc** (R8)
   **Given** một ngày có nhiều việc hơn ô chứa được
   **When** nhìn lưới
   **Then** ô ghi còn bao nhiêu việc nữa, bấm vào thì thấy đủ danh sách của ngày đó
5. **Tóm tắt hôm nay** (R10)
   **Given** hôm nay có 2 sự kiện, 3 task đến ngày chưa xong, 1 task đã xong, và 4 task quá hạn chưa xong
   **When** mở trang Lịch, ở bất kỳ tháng nào
   **Then** đầu trang ghi 2 sự kiện hôm nay, 3 task hôm nay, 4 task quá hạn
   **And** bấm vào số task thì thấy danh sách của chúng, từ đó mở được từng task
6. **Sang module Task** (R7, R10)
   **Given** một task trên lịch hay trong danh sách
   **When** bấm vào nó
   **Then** app sang trang Task và mở đúng task đó để xem, sửa; nút quay lại của trình duyệt về lại Lịch
7. **Tạo từ một ngày** (R10)
   **Given** lưới tháng
   **When** bấm vào chỗ trống của một ngày
   **Then** chọn tạo sự kiện hoặc task; sự kiện mở hộp thêm đã điền ngày đó; task chỉ cần tên (để trống được), lưu xong có Due date là ngày đó, Status mặc định, và hiện ngay trên lưới
8. **Sửa và xóa sự kiện** (R8)
   **Given** một sự kiện trên lưới, kể cả đã qua hay xa hơn 30 ngày
   **When** bấm vào nó
   **Then** xem được chi tiết, sửa và xóa có xác nhận như hiện nay; nút "Thêm sự kiện" vẫn có
9. **Điện thoại** (R8, R10)
   **Given** màn rộng dưới 720px
   **When** mở trang Lịch
   **Then** lưới tháng vừa màn, không cuộn ngang, mỗi ngày ghi số việc; bấm một ngày thì thấy danh sách của ngày đó bên dưới và làm được tiêu chí 6 đến 8
10. **Lỗi** (R7, R8)
    **Given** không tải được sự kiện hoặc task, hay việc đã bị xóa ở nơi khác
    **When** xem hoặc bấm vào nó
    **Then** app báo bằng lời thường và cho thử lại; một bên lỗi thì bên kia vẫn hiện; việc đã mất thì nạp lại
11. **Tốc độ và tài liệu** (R8)
    **Given** 200 sự kiện, nhiều sự kiện lặp, và 500 task
    **When** mở hoặc chuyển tháng
    **Then** lưới hiện dưới 3 giây
    **And** trang `/documentation` mô tả các thao tác trên

## Boundaries

- Chưa có: kiểu xem Tuần và Ngày (story 7); kéo thả việc sang ngày khác; nhắc hạn task (story 4); lọc theo loại việc; đồng bộ với Google Calendar thật.
- Không đổi: cách tính lần lặp, chuông "Nhắc việc" và nhắc của sự kiện.
- Chỉ giống Google Calendar về bố cục và cách dùng; màu và kiểu chữ theo DESIGN.md.

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-task-kieu-notion/epic-task-kieu-notion.md
- sibling — _bmad-output/initiative-thanghub/tickets/epic-task-kieu-notion/tickets/story-chu-du-an-tu-sua-gia-tri-cua-cac-cot-chon.md
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md (AD-1, AD-3)
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md

## Notes

- Rủi ro vừa: thay màn Lịch đang dùng; sửa, xóa sự kiện phải giữ được.
- Decision: 2026-12-04 giống Google Calendar với Tháng, Tuần, Ngày; story này làm Tháng, story 7 làm Tuần và Ngày.
- Decision: 2026-12-04 tạo được sự kiện hoặc task từ một ngày.
- Decision: 2026-12-04 tóm tắt gồm hôm nay và quá hạn.
- Decision: 2026-12-04 Lưới tháng thay danh sách "30 ngày tới" hiện nay.
- Decision: 2026-12-04 Quá hạn là task chưa xong có Due date trước hôm nay; task chỉ có Start date không tính quá hạn.
- Decision: 2026-12-04 Tạo task từ lịch thì ở lại trang Lịch; chỉ khi bấm vào task mới sang trang Task.
- Decision: 2026-12-04 Làm giao diện không cần bản vẽ UX riêng; theo DESIGN.md và bố cục lưới của Google Calendar.

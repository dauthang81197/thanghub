---
id: 6
type: story
title: "Chủ dự án thêm cột riêng và ẩn hiện cột"
parent: epic-task-kieu-notion
covers: [R3]
after: [2]
refined: true
hitl: false
risk: high
---

# Chủ dự án thêm cột riêng và ẩn hiện cột

## Description

Chủ dự án tự thêm cột riêng cho bảng task và nhập giá trị cho từng task, đổi tên hay xóa cột đó, và ẩn bớt cột không cần. Đây là phần còn thiếu để bảng task dùng được như database Notion trước khi làm lọc và board.

## Requirements

1. **Thêm cột** (R3)
   **Given** trang Task
   **When** bấm "Cột", chọn thêm cột, nhập tên và chọn một trong bảy kiểu: chữ, số, chọn một, chọn nhiều, ngày giờ, checkbox, link
   **Then** cột mới đứng cuối bảng, có trong hộp sửa task, mọi task đang có để trống ô đó, tải lại vẫn còn
   **And** làm được cả khi chưa có task nào
2. **Tên cột** (R3)
   **Given** bảng có cột "Người làm"
   **When** thêm hoặc đổi tên một cột thành tên trống, quá 50 ký tự, hay trùng một cột khác kể cả cột có sẵn (không phân biệt hoa thường, thừa khoảng trắng)
   **Then** app từ chối, báo đúng ô, không đổi gì
3. **Nhập chữ, số, checkbox** (R3)
   **Given** ba cột riêng kiểu chữ, số, checkbox
   **When** nhập giá trị ngay trong ô (Enter lưu, Esc bỏ) hoặc đánh dấu
   **Then** giá trị còn đúng sau khi tải lại; xóa trắng thì ô trống, checkbox mặc định chưa đánh dấu
   **And** chữ dài tối đa 5000 ký tự; ô số nhận số âm và số thập phân (dấu phẩy hay chấm), từ chối chữ và báo đúng ô
4. **Nhập ngày giờ và link** (R3)
   **Given** cột kiểu ngày giờ và cột kiểu link
   **When** nhập ngày (giờ tùy chọn) hoặc một địa chỉ
   **Then** ngày giờ hiện và nhập như Due date, theo Asia/Ho_Chi_Minh; link bắt đầu bằng http:// hoặc https:// được lưu và mở ở tab mới khi bấm, vẫn sửa được
   **And** link dạng khác thì bị từ chối và báo đúng ô
5. **Cột chọn riêng** (R3; R2)
   **Given** một cột riêng kiểu chọn một và một cột chọn nhiều
   **When** gõ tên mới ngay trong ô, hoặc mở menu của cột
   **Then** thêm, đổi tên, đổi màu, sắp thứ tự và xóa giá trị làm được như Priority và Tags, gồm chọn giá trị thay thế hoặc "Để trống" khi giá trị đang có task dùng
   **And** giá trị của cột này không lẫn sang cột khác
6. **Đổi tên cột riêng** (R3)
   **Given** một cột riêng đã có dữ liệu
   **When** đổi tên từ menu của cột
   **Then** tên mới hiện ở bảng và hộp sửa, giá trị giữ nguyên
7. **Xóa cột riêng** (R3)
   **Given** một cột riêng đang có giá trị ở 3 task
   **When** bấm xóa cột
   **Then** app hỏi trong trang, ghi rõ 3 task đang có giá trị và không khôi phục được; Hủy thì không đổi gì
   **And** xác nhận thì cột, giá trị và danh sách giá trị chọn của nó mất; task và các cột khác không đổi; tạo cột cùng tên sau đó thì trống
   **And** cột có sẵn không có thao tác đổi tên hay xóa cột
8. **Ẩn và hiện** (R3)
   **Given** bảng có cột có sẵn và cột riêng
   **When** ẩn một cột bất kỳ trừ Task name, từ menu của cột hoặc từ "Cột"
   **Then** cột đó không còn ở bảng, thẻ trên điện thoại và hộp sửa task; "Cột" cho biết cột nào đang ẩn và hiện lại được, giá trị còn nguyên và cột về đúng chỗ cũ
   **And** lựa chọn còn sau khi tải lại và giống nhau trên mọi máy
9. **Điện thoại** (R3)
   **Given** màn rộng dưới 720px
   **When** dùng nút "Cột" và hộp sửa task
   **Then** làm được mọi thao tác ở tiêu chí 1 đến 8, không cuộn ngang; thẻ vẫn chỉ ghi những gì đang ghi, cột riêng xem và nhập trong hộp sửa
10. **Lỗi** (R3)
    **Given** một thay đổi bị từ chối hoặc không gửi được, hay cột đang sửa đã bị xóa ở nơi khác
    **When** lưu thay đổi đó
    **Then** app báo lý do bằng lời thường và hiện lại đúng dữ liệu đang lưu; xóa cột thì mất hết cùng lúc hoặc không đổi gì
11. **Giữ dữ liệu, tốc độ và tài liệu** (R3)
    **Given** task đã ghi trước khi có story này, rồi 500 task với 10 cột riêng đều có giá trị
    **When** triển khai, mở trang Task, rồi xóa một cột
    **Then** task cũ giữ nguyên giá trị; mỗi việc xong dưới 3 giây
    **And** trang `/documentation` mô tả các thao tác trên

## Boundaries

- Chưa có: sắp lại thứ tự cột và đổi kiểu cột (story 8); lọc, sắp xếp, tìm, board (story 3); nhắc hạn (story 4).
- Cột riêng kiểu ngày giờ không đưa task lên trang Lịch và không nhắc; cột riêng chọn một không có dấu "Xong".
- Ẩn cột chỉ đổi cái nhìn ở trang Task: trang Lịch, ngày đã ghi nhận và dữ liệu không đổi; task mới vẫn nhận trạng thái mặc định khi Status đang ẩn.
- Không đổi: ghi, sửa, xóa task và sửa giá trị cột có sẵn như story 1 và 2.

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-task-kieu-notion/epic-task-kieu-notion.md
- sibling — _bmad-output/initiative-thanghub/tickets/epic-task-kieu-notion/tickets/story-chu-du-an-tu-sua-gia-tri-cua-cac-cot-chon.md
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md

## Notes

- Rủi ro cao: xóa một cột bỏ dữ liệu ở nhiều task cùng lúc, không khôi phục được; dữ liệu task đang chạy trên production.
- Kiểm thêm ngoài tiêu chí: trên dữ liệu mẫu, đếm task và giá trị các cột khác trước và sau khi xóa một cột; không con số nào ngoài cột bị xóa thay đổi.
- Decision: 2026-12-04 cột đã ẩn thì ẩn ở bảng, thẻ và hộp sửa; lựa chọn chung cho mọi máy.
- Decision: 2026-12-04 xóa cột riêng có dữ liệu: xác nhận rồi xóa hẳn, không bắt gõ tên.
- Decision: 2026-12-04 sắp thứ tự cột và đổi kiểu cột tách sang story 8.
- Decision: 2026-12-04 Nút "Cột" luôn có trên trang Task, cả máy tính, để thêm cột và hiện lại cột đã ẩn; đổi tên, xóa, ẩn cũng làm được bằng cách bấm tiêu đề cột.
- Decision: 2026-12-04 Tên cột tối đa 50 ký tự và không trùng nhau.
- Decision: 2026-12-04 Chữ tối đa 5000 ký tự; số nhận âm và thập phân; link chỉ nhận http và https.
- Decision: 2026-12-04 Thẻ trên điện thoại không ghi thêm cột riêng.

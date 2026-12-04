---
id: 7
type: story
title: "Chủ dự án xem lịch theo tuần và ngày"
parent: epic-task-kieu-notion
covers: [R7, R10]
after: [5]
refined: true
hitl: false
risk: medium
---

# Chủ dự án xem lịch theo tuần và ngày

## Description

Trang Lịch thêm kiểu xem Tuần và Ngày chia theo khung giờ, với cùng sự kiện, task và thao tác như lưới tháng.

## Requirements

1. **Chuyển kiểu xem** (R10)
   **Given** trang Lịch
   **When** chọn Tháng, Tuần hoặc Ngày
   **Then** lưới đổi theo, giữ ngày đang chọn; nút trước, sau chuyển đúng một tháng, tuần hay ngày; "Hôm nay" về hôm nay
2. **Nhớ lựa chọn** (R10)
   **Given** lần đầu mở trên một máy thì là Tháng
   **When** đã chọn kiểu khác rồi mở lại trang Lịch hay tải lại
   **Then** hiện đúng kiểu dùng gần nhất trên máy đó
3. **Lưới tuần và ngày** (R10, R7)
   **Given** một sự kiện 09:00, một task hạn 14:30, một task không giờ và một task đã xong
   **When** xem tuần (thứ Hai đầu tuần) hoặc ngày đó
   **Then** việc có giờ nằm đúng khung giờ, việc không giờ ở hàng "Cả ngày"; task xong gạch ngang; hôm nay được đánh dấu
   **And** việc lúc 00:00 và 23:59 vẫn xem được
4. **Việc trùng giờ** (R10)
   **Given** nhiều việc bắt đầu sát nhau
   **When** xem khung giờ đó
   **Then** mọi việc đều thấy và bấm được, không cái nào che mất cái khác
5. **Thao tác trên việc** (R7, R10)
   **Given** một việc trên lưới tuần hay ngày
   **When** bấm vào
   **Then** như lưới tháng: sự kiện xem, sửa, xóa có xác nhận; task sang trang Task, Back về đúng kiểu xem và ngày
6. **Tạo từ khung giờ** (R10)
   **Given** một khung giờ hoặc ô "Cả ngày"
   **When** bấm vào chỗ trống
   **Then** chọn tạo sự kiện hoặc task; sự kiện điền sẵn ngày và giờ (từ ô "Cả ngày" thì chỉ điền ngày), task lưu với hạn đúng ngày giờ đó (từ ô "Cả ngày" thì không giờ)
7. **Điện thoại** (R10)
   **Given** màn rộng dưới 720px, xem Tuần
   **When** bấm một ngày trong hàng 7 ngày
   **Then** hiện khung giờ của riêng ngày đó, làm được tiêu chí 5 và 6, không cuộn ngang
8. **Mở đúng chỗ** (R10)
   **Given** xem tuần hoặc ngày
   **When** lưới hiện ra
   **Then** thấy ngay khoảng giờ làm việc từ 07:00, hoặc sớm hơn nếu có việc sớm hơn, không phải kéo từ 00:00
9. **Giữ nguyên và lỗi** (R10)
   **Given** kiểu xem nào
   **When** dùng trang
   **Then** tóm tắt hôm nay vẫn đúng, lỗi tải được báo như lưới tháng và không ghi ngày chưa tải là trống
10. **Tốc độ và tài liệu** (R10)
    **Given** 200 sự kiện, nhiều sự kiện lặp, và 500 task
    **When** chuyển kiểu xem hay chuyển tuần
    **Then** hiện dưới 3 giây
    **And** trang `/documentation` mô tả các thao tác trên

## Boundaries

- Chưa có: thời lượng hay giờ kết thúc của sự kiện (mỗi việc là một mốc giờ); kéo thả hay kéo giãn việc; nhắc hạn task (story 4); đồng bộ Google Calendar.
- Không đổi: lưới tháng, cách tính lần lặp, nhắc sự kiện, dữ liệu đang lưu.

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-task-kieu-notion/epic-task-kieu-notion.md
- sibling — _bmad-output/initiative-thanghub/tickets/epic-task-kieu-notion/tickets/story-chu-du-an-xem-viec-trong-ngay-va-luoi-thang-gom-su-kien-va-t.md
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md

## Notes

- Rủi ro vừa: thêm vào màn Lịch đang dùng.
- Decision: 2026-12-04 điện thoại xem Tuần bằng hàng 7 ngày, chọn ngày thì xem khung giờ của ngày đó.
- Decision: 2026-12-04 bấm khung giờ trống thì chọn tạo sự kiện hoặc task.
- Decision: 2026-12-04 nhớ kiểu xem dùng gần nhất trên từng máy; lần đầu là Tháng.
- Decision: 2026-12-04 Khung giờ chia theo từng giờ; bấm khung nào thì điền giờ tròn của khung đó.
- Decision: 2026-12-04 Sự kiện không có giờ kết thúc nên mỗi việc vẽ thành một ô gọn trong khung giờ bắt đầu, không vẽ khối dài theo thời lượng.
- Decision: 2026-12-04 Mở lưới tại 07:00.
- Decision: 2026-12-04 Làm giao diện không cần bản vẽ UX riêng, như lưới tháng.

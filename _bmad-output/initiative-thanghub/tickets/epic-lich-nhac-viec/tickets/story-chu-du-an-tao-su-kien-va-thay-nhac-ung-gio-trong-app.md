---
id: 1
type: story
title: "Chủ dự án tạo sự kiện và thấy nhắc đúng giờ trong app"
parent: epic-lich-nhac-viec
covers: [R1, R3, R4, R5, R6, R7]
after: ["1.1"]
refined: true
hitl: false
risk: medium
---

# Chủ dự án tạo sự kiện và thấy nhắc đúng giờ trong app

## Description

Chủ dự án tạo sự kiện một lần với giờ và mức nhắc, xem các lần sắp tới, và thấy nhắc hiện trên chuông đúng giờ với Đã xem và Hoãn 10 phút; ReminderService dùng chung dựng ở core.

## Requirements

Phủ R1 (phần không lặp), R3, R4, R5, R6, R7 của epic. Kiểu lặp, sửa và xóa thuộc story 4.2.

**Acceptance criteria**

1. Given đã đăng nhập, when tạo sự kiện có tên, ngày, giờ (giờ Việt Nam), ghi chú tùy chọn và mức nhắc (đúng giờ, 10 phút, 30 phút, 1 giờ hoặc 1 ngày trước), then sự kiện hiện trong danh sách sắp tới và còn sau khi tải lại (R1).
2. Given tên trống, ngày hoặc giờ sai định dạng, hoặc mức nhắc lạ, when lưu, then không lưu và lỗi nêu đúng trường (`field`) (R1).
3. Given nhiều sự kiện trong 30 ngày tới, when mở trang Lịch, then thấy chúng nhóm theo ngày, gần nhất trước; sự kiện quá 30 ngày hoặc đã qua không hiện; không có sự kiện thì có thông báo rõ chưa có (R3).
4. Given sự kiện 10:00 nhắc trước 10 phút, when đến 09:50 (trong ±1 phút), then chuông có chấm và danh sách nhắc có một nhắc nêu tên và giờ sự kiện (R4, R5).
5. Given job quét chạy hai lần liền hoặc hai bản cùng lúc, when một nhắc đến hạn, then chỉ có một nhắc hiện (R4).
6. Given nhắc đang hiện, when bấm Đã xem, then nhắc rời danh sách chưa xem, chấm mất khi hết nhắc chưa xem (R5).
7. Given nhắc đang hiện, when bấm Hoãn 10 phút, then nhắc mất khỏi danh sách và hiện lại sau 10 phút (±1 phút) (R5).
8. Given app tắt lúc nhắc đến hạn, when app chạy lại và quét, then nhắc vẫn hiện và được ghi nhận là trễ (R4, R6).
9. Given sự kiện có giờ nhắc đã qua lúc tạo (ví dụ sự kiện sau 5 phút nhưng nhắc trước 1 giờ), when lưu, then sự kiện lưu được và không tạo nhắc (R1, R4).
10. Given nhắc đã hiện, when đọc dữ liệu, then mỗi nhắc có giờ đáng ra phải nhắc và giờ thực sự hiện, và tính được tỉ lệ nhắc trong ±1 phút (R6).
11. Given sự kiện tạo vào các ngày khác nhau, when đếm ngày theo thời điểm tạo, then ra đúng số ngày (R7, OKR-1).
12. Given module khác, when tạo hoặc hủy nhắc qua ReminderService ở core theo (loại nguồn, id nguồn), then nhắc xuất hiện và biến mất đúng, và `core` không phụ thuộc `calendar` (R4, AD-5).
13. Given chưa đăng nhập, when gọi API lịch hoặc nhắc, then 401 theo RFC 9457 (INV-2).
14. Given 200 sự kiện, when mở danh sách sắp tới, then hiện dưới 3 giây (counter-metric của PRD).

## Boundaries

- Chưa có kiểu lặp, sửa, xóa sự kiện (story 4.2).
- Không gửi email, thông báo trình duyệt, lưới tháng, họp video (epic Parked).
- Module `calendar` chỉ phụ thuộc `core`; nhắc ở `core` (bảng tiền tố `core_`), sự kiện ở bảng tiền tố `cal_` (AD-1, AD-3, AD-4, AD-5).
- Hoàn thành thì thêm mục "Lịch và nhắc việc" vào `/documentation` (quy ước dự án).
- Một check ngoài tiêu chí khi xong: chạy app và để một nhắc đến hạn thật (đặt giờ gần), xem chuông hiện trong ±1 phút.

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-lich-nhac-viec/epic-lich-nhac-viec.md, Requirements R1, R3–R7
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md, AD-4, AD-5

## Notes

- Assumption: khung xem sắp tới 30 ngày; sự kiện đã qua vẫn lưu nhưng không tạo nhắc; bố cục theo ux-system hiện có, không có thiết kế riêng cho epic (mức hobby). Chờ chủ dự án phản đối.

---
id: 2
type: story
title: "Chủ dự án đặt sự kiện lặp, sửa và xóa sự kiện"
parent: epic-lich-nhac-viec
covers: [R1, R2, R3]
after: [1]
refined: true
hitl: false
risk: medium
---

# Chủ dự án đặt sự kiện lặp, sửa và xóa sự kiện

## Description

Chủ dự án đặt sự kiện lặp hằng ngày, tuần, tháng, và sửa hoặc xóa sự kiện thì nhắc chưa đến đổi hoặc bỏ theo.

## Requirements

Phủ R1 (kiểu lặp), R2, R3 (các lần lặp trong danh sách sắp tới) của epic.

**Acceptance criteria**

1. Given tạo sự kiện hằng ngày, hằng tuần hoặc hằng tháng từ một ngày bắt đầu, when xem danh sách sắp tới, then thấy từng lần xảy ra trong 30 ngày tới, mỗi lần dưới đúng ngày của nó (R1, R3).
2. Given sự kiện hằng tuần bắt đầu thứ Ba, when xem 30 ngày tới, then mọi lần đều rơi vào thứ Ba (R1).
3. Given sự kiện hằng tháng bắt đầu ngày 31, when tháng đó chỉ có 30 ngày, then lần của tháng đó rơi vào ngày cuối tháng (R1).
4. Given sự kiện lặp có mức nhắc, when một nhắc hiện, then nhắc của lần kế tiếp được lên lịch, và tại mọi thời điểm chỉ có một nhắc chưa đến cho sự kiện đó (R1).
5. Given sự kiện lặp bắt đầu trong quá khứ, when xem, then chỉ hiện các lần từ bây giờ trở đi và lần nhắc kế là lần sắp tới gần nhất (R1, R3).
6. Given một sự kiện, when sửa tên, ngày, giờ, kiểu lặp, mức nhắc hoặc ghi chú rồi lưu, then danh sách đổi theo và còn sau khi tải lại; dữ liệu sai bị từ chối nêu đúng trường (R2).
7. Given sự kiện có nhắc chưa đến, when sửa giờ hoặc mức nhắc, then nhắc cũ bị bỏ và nhắc mới đúng giờ mới; nhắc đã hiện giữ nguyên (R2).
8. Given sự kiện, when xóa và xác nhận, then sự kiện và nhắc chưa đến của nó biến mất, nhắc đã hiện giữ nguyên; hủy ở bước xác nhận thì không đổi (R2).
9. Given sự kiện đã xóa, when sửa hoặc xóa lại, then báo sự kiện không còn (404) và giao diện nạp lại danh sách (R2).
10. Given chưa đăng nhập, when gọi API sửa, xóa, then 401 (INV-2).
11. Given 200 sự kiện trong đó nhiều sự kiện lặp, when mở danh sách sắp tới, then hiện dưới 3 giây (counter-metric của PRD).

## Boundaries

- Không chọn thứ trong tuần, không ngày kết thúc lặp, không sửa riêng một lần của chuỗi lặp (sửa áp cho cả sự kiện) (epic Parked).
- Không đổi ReminderService và chuông của story 4.1 ngoài việc lên lịch nhắc lần kế.
- Hoàn thành thì cập nhật mục "Lịch và nhắc việc" ở `/documentation`.

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-lich-nhac-viec/epic-lich-nhac-viec.md, Requirements R1–R3
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md, AD-4, AD-5

## Notes

- Assumption: hằng tháng rơi vào tháng ngắn thì lấy ngày cuối tháng; sửa áp cho cả chuỗi lặp; xóa là xóa hẳn có xác nhận. Chờ chủ dự án phản đối.

---
type: epic
title: "Chủ dự án tạo sự kiện lặp và thấy nhắc đúng giờ trong app."
parent: initiative-thanghub
covers: [R5]
sources: [_bmad-output/initiative-thanghub/prd-thanghub/prd-thanghub.md]
companions: [_bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md]
after: []
refined: true
risk: medium
---

# Lịch và nhắc việc

## Description

Chủ dự án tạo sự kiện lặp và thấy nhắc đúng giờ trong app.

## Outcome

Chủ dự án dùng được chuyên mục này hằng ngày.

## Requirements

- R1 (parent R5): Chủ dự án tạo sự kiện gồm tên, ngày, giờ (giờ Việt Nam), ghi chú tùy chọn, kiểu lặp (không lặp, hằng ngày, hằng tuần, hằng tháng) và mức nhắc trước (đúng giờ, 10 phút, 30 phút, 1 giờ, 1 ngày).
- R2 (parent R5): Chủ dự án sửa và xóa sự kiện; nhắc chưa đến của nó đổi hoặc bỏ theo.
- R3 (parent R5): Chủ dự án xem các lần sắp tới trong 30 ngày, nhóm theo ngày, gần nhất trước.
- R4 (parent R5, OKR-3): Nhắc hiện trong app đúng giờ trong khoảng ±1 phút; nhắc là khái niệm dùng chung ở `core` (ReminderService, kênh trong app) để epic task dùng lại (AD-5).
- R5 (parent R5): Chuông có chấm khi có nhắc chưa xem; mở ra thấy danh sách nhắc; mỗi nhắc bấm Đã xem hoặc Hoãn 10 phút.
- R6 (parent R5, OKR-3): Mỗi nhắc lưu giờ đáng ra phải nhắc và giờ thực sự hiện, để đọc được tỉ lệ đúng giờ từ dữ liệu.
- R7 (parent R5, OKR-1): Mỗi sự kiện lưu thời điểm tạo để đếm được số ngày có ghi nhận.

## Constraints

- C1 Giờ nhập và hiện theo Asia/Ho_Chi_Minh, lưu UTC; ID UUID v7; bảng sự kiện tiền tố `cal_`, bảng nhắc ở `core` tiền tố `core_`; module `calendar` chỉ phụ thuộc `core` (arch-spine AD-1, AD-3).
- C2 Job quét định kỳ mỗi phút, chạy hai lần vẫn chỉ hiện một nhắc; không Kafka, Redis (AD-4).
- C3 Chỉ kênh trong app, không gửi email (OQ-2, AD-5); mọi API cần xác thực, lỗi theo RFC 9457 kèm `field` (INV-2).

## Done when

- Tạo sự kiện lặp và thấy nhắc trong app đúng giờ (OKR-3); xây ReminderService ở core (AD-5).
- Sửa hoặc xóa sự kiện thì nhắc chưa đến đổi hoặc biến mất; Đã xem và Hoãn 10 phút hoạt động.
- Đọc được từ dữ liệu tỉ lệ nhắc đúng giờ ±1 phút (OKR-3) và số ngày có sự kiện mới (OKR-1).

## Boundaries

- Không gồm họp video và gửi email (OQ-2).

## References

- parent — _bmad-output/initiative-thanghub/initiative-thanghub.md, Requirements R5
- prd — _bmad-output/initiative-thanghub/prd-thanghub/prd-thanghub.md
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md
- Decision: 2026-12-03 mức hobby, bỏ qua prd-epic và offer UX/kiến trúc riêng: parent R5, PRD E05 và AD-4, AD-5 đủ; chủ dự án chốt các điểm sản phẩm (lặp không/ngày/tuần/tháng, mức nhắc chọn từ vài mức, chuông kèm danh sách với Đã xem và Hoãn 10 phút, danh sách sắp tới).
- Parked: chọn thứ trong tuần, lưới lịch tháng, thông báo trình duyệt, gửi email (OQ-2), họp video, màn xem OKR-3 (hiện đọc bằng truy vấn trên dữ liệu).
- Assumption: khung xem sắp tới 30 ngày; hằng tháng rơi vào tháng ngắn thì lấy ngày cuối tháng; sự kiện đã qua vẫn lưu nhưng không tạo nhắc; nhắc đến hạn lúc app tắt thì hiện ở lần quét kế và ghi là trễ.

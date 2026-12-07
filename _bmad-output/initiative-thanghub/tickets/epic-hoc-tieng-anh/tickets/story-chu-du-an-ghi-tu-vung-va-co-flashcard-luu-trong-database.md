---
id: 4
type: story
title: "Chủ dự án ghi từ vựng và có flashcard lưu trong database"
parent: epic-hoc-tieng-anh
covers: [R6, R8]
after: [1]
refined: true
hitl: false
risk: low
---

# Chủ dự án ghi từ vựng và có flashcard lưu trong database

## Description

Chủ dự án gửi từ vựng đã học bằng văn bản tự do, hệ thống tạo flashcard gồm từ, nghĩa và ví dụ, lưu database và không sinh task. Chủ dự án xem, tìm, sửa và xóa thẻ ngay trong trang Học tiếng Anh.

## Requirements

1. **Từ vựng thành flashcard** (R6 / E07-FR-11)
   **Given** trang Học tiếng Anh có phần Từ vựng với một ô nhập tự do
   **When** chủ dự án gửi "hôm nay học: reluctant, ubiquitous, to cope with"
   **Then** có ba thẻ, mỗi thẻ có từ, nghĩa tiếng Việt và một câu ví dụ
   **And** tải lại thì ba thẻ vẫn còn

2. **Không sinh task** (R6 / E07-FR-11)
   **Given** ba thẻ vừa tạo
   **When** xem module Task và Lịch
   **Then** không có task hay sự kiện mới nào

3. **Tìm, sửa, xóa thẻ** (R6 / E07-FR-13)
   **Given** có nhiều thẻ
   **When** tìm theo từ hoặc theo nghĩa, sửa nghĩa của một thẻ, xóa một thẻ
   **Then** tìm ra đúng thẻ, sửa còn sau khi tải lại, xóa có bước xác nhận rồi mất hẳn

4. **AI lỗi không mất ghi chú** (R6 / E07-FR-11)
   **Given** AI lỗi khi tạo thẻ
   **When** chủ dự án gửi từ vựng
   **Then** ghi chú vẫn lưu, báo chưa tạo được thẻ và cho thử lại
   **And** thử lại thì tạo được, không tạo thẻ trùng

5. **Đoạn không có từ nào** (R6 / E07-FR-11)
   **Given** chủ dự án gửi đoạn không chứa từ vựng
   **When** AI không tách được từ nào
   **Then** báo không tìm thấy từ, không tạo thẻ

6. **Thẻ không có ảnh vẫn đủ** (R6 / E07-FR-12)
   **Given** thẻ chưa có ảnh (ảnh hoãn)
   **When** chủ dự án xem thẻ
   **Then** thẻ hiển thị đầy đủ, không có khoảng trống hay lỗi do thiếu ảnh

7. **Đếm được ngày có ghi nhận** (R8 / OKR-1)
   **Given** thẻ tạo vào hai ngày khác nhau
   **When** đếm số ngày có thẻ mới bằng truy vấn
   **Then** ra đúng hai ngày theo giờ Việt Nam

8. **Xác thực và lỗi** (R6 / C2)
   **Given** API flashcard
   **When** gọi không có đăng nhập, hoặc sửa thẻ bỏ trống từ
   **Then** trả 401, hoặc lỗi RFC 9457 kèm `field`

9. **Giao diện và trạng thái** (R6 / E07-FR-13)
   **Given** phần Từ vựng
   **When** đang tải, lỗi, chưa có thẻ, danh sách dài
   **Then** mỗi trạng thái có chữ, tìm kiếm không chỉ dựa vào màu
   **And** dùng được trên điện thoại

10. **Tài liệu chức năng** (R6 / quy ước dự án)
   **Given** chức năng đã làm xong
   **When** mở trang /documentation
   **Then** mục Học tiếng Anh thêm phần Từ vựng và flashcard, ghi số story 7.4; ảnh flashcard ghi là sắp làm

## Boundaries

- Không có: ảnh flashcard (hoãn), lật thẻ kiểu chấm điểm, task ôn từ vựng, ôn giãn cách, phát âm.
- Must not change: bài ôn, task và buổi ôn của 7.1 đến 7.3.

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-hoc-tieng-anh/epic-hoc-tieng-anh.md, Requirements, Constraints C1-C4
- prd — _bmad-output/initiative-thanghub/tickets/epic-hoc-tieng-anh/prd-epic-hoc-tieng-anh/prd-epic-hoc-tieng-anh.md
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md; _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md#component-patterns, #state-patterns
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md (AD-1, AD-3, quy ước thời gian, lỗi API)

## Notes

- Assumption: từ gửi trùng với thẻ có sẵn vẫn tạo thẻ mới, như Sách cho phép tên trùng; chủ dự án tự xóa.
- Parked: ảnh flashcard (R7) ngoài story này, xem epic.
- Từ 7.3: GET /lessons/{id} không còn trả đáp án; bài ôn có passed và bestScore. Flashcard (7.4) không dính task nên không cần khóa.

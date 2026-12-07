---
id: 2
type: story
title: "Chủ dự án có task ôn và buổi ôn 22:00 trên Lịch với nhắc trong app"
parent: epic-hoc-tieng-anh
covers: [R3]
after: [1, '4.1', '5.1']
refined: true
hitl: false
risk: medium
---

# Chủ dự án có task ôn và buổi ôn 22:00 trên Lịch với nhắc trong app

## Description

Sau khi có bài ôn, mỗi lỗi thành một task trong module Task và các task được gom thành buổi 22:00 trên Lịch kèm nhắc đúng giờ trong app. Story này tạo đường nối giữa module `english` với Task, Lịch và `ReminderService`.

## Requirements

1. **Mỗi lỗi một task** (R3 / E07-FR-05)
   **Given** một lần gửi đã sinh ba bài ôn
   **When** hệ thống xếp lịch ôn
   **Then** ba task xuất hiện trong module Task, tên theo tên lỗi, ở trạng thái đứng đầu danh sách trạng thái
   **And** mỗi task có hạn là ngày của buổi ôn và mở được bài ôn tương ứng

2. **Gom thành buổi tối đa 5** (R3 / E07-FR-06)
   **Given** một lần gửi có 12 bài ôn
   **When** hệ thống chia buổi
   **Then** ra ba buổi, mỗi buổi 4 task, không buổi nào quá 5
   **And** một lần gửi có 5 bài trở xuống thì chỉ một buổi

3. **Buổi vào 22:00 giờ Việt Nam** (R3 / E07-FR-06)
   **Given** chủ dự án gửi lúc 20:00
   **When** buổi ôn được đặt
   **Then** sự kiện nằm lúc 22:00 giờ Việt Nam ngày hôm nay
   **And** gửi sau 22:00 thì buổi đầu là 22:00 ngày hôm sau; nhiều buổi rải mỗi ngày một buổi liên tiếp

4. **Buổi còn chỗ thì nhận thêm** (R3 / E07-FR-06)
   **Given** đã có buổi 22:00 hôm nay với 3 task và chủ dự án gửi thêm 4 lỗi lúc 21:00
   **When** hệ thống xếp
   **Then** 2 task vào buổi hôm nay cho đủ 5, 2 task còn lại sang buổi ngày mai

5. **Buổi hiện trên Lịch** (R3 / E07-FR-06)
   **Given** một buổi ôn đã được tạo
   **When** mở trang Lịch ở lưới tháng và tuần
   **Then** thấy sự kiện "Ôn tiếng Anh (N bài)" lúc 22:00, ghi chú liệt kê tên các lỗi
   **And** các task ôn cũng hiện theo hạn như task thường

6. **Nhắc đúng giờ trong app** (R3 / E07-FR-07)
   **Given** buổi ôn lúc 22:00 đã được đặt
   **When** đến 22:00
   **Then** nhắc hiện ở chuông trong app trong khoảng ±1 phút
   **And** dùng cơ chế nhắc sẵn có (`ReminderService`), chỉ kênh trong app, không gửi email

7. **Tách rời nhau** (R3 / E07-FR-05)
   **Given** buổi ôn, task ôn và bài ôn đã tạo
   **When** chủ dự án xóa sự kiện buổi ôn, hoặc xóa một task ôn
   **Then** xóa sự kiện thì task vẫn còn; xóa task thì bài ôn vẫn còn trong Học tiếng Anh

8. **Task hoặc Lịch lỗi không mất bài** (R3 / E07-FR-05)
   **Given** module Task hoặc Lịch báo lỗi khi tạo
   **When** hệ thống xếp lịch
   **Then** ghi chú và bài ôn vẫn còn, báo bài chưa xếp được lịch
   **And** bấm thử lại thì xếp được và không tạo task hay sự kiện trùng

9. **Xếp lịch chạy hai lần không trùng** (R3 / E07-FR-05)
   **Given** một bài ôn đã có task
   **When** bước xếp lịch chạy lại vì thử lại hoặc lỗi giữa chừng
   **Then** vẫn đúng một task cho bài đó

10. **Ranh giới module** (R3 / C1)
   **Given** đường nối với Task và Lịch
   **When** chạy kiểm tra kiến trúc trong CI
   **Then** vẫn xanh theo cách người build đã chốt trong plan, và cách đó được ghi thành quyết định (câu hỏi mở của epic)

11. **Giao diện và trạng thái** (R3 / E07-FR-06)
   **Given** trang Học tiếng Anh
   **When** bài ôn đã xếp lịch, chưa xếp được, đang xếp
   **Then** mỗi bài cho thấy buổi ôn và ngày giờ của nó hoặc lý do chưa có, bằng chữ không chỉ màu

12. **Tài liệu chức năng** (R3 / quy ước dự án)
   **Given** chức năng đã làm xong
   **When** mở trang /documentation
   **Then** mục Học tiếng Anh thêm phần buổi ôn 22:00, task và nhắc, ghi số story 7.2

## Boundaries

- Không có: làm trắc nghiệm và khóa Done (7.3), flashcard, email nhắc, ôn giãn cách.
- Must not change: task thường, sự kiện thường, cách nhắc của sự kiện thường.

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-hoc-tieng-anh/epic-hoc-tieng-anh.md, Requirements, Constraints C1-C4
- prd — _bmad-output/initiative-thanghub/tickets/epic-hoc-tieng-anh/prd-epic-hoc-tieng-anh/prd-epic-hoc-tieng-anh.md
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md; _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md#component-patterns, #state-patterns
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md (AD-1, AD-3, quy ước thời gian, lỗi API)
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md#key-flows

## Notes

- Assumption: tối đa 5 task mỗi buổi và chia đều (12 bài thành 4+4+4); PRD epic nói 4–5 task một buổi nhưng không nói rõ khi chỉ có 6 bài.
- Assumption: buổi còn chỗ (dưới 5 task) nhận thêm task của lần gửi sau.
- Open question: cách `english` nối với Task và Lịch mà giữ AD-1; người build chốt trong plan (checkpoint).

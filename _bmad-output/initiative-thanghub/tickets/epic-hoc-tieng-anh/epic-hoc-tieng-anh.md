---
type: epic
title: "Chủ dự án ghi lỗi tiếng Anh, được AI sinh bài ôn và có buổi ôn 22:00 trên Lịch."
parent: initiative-thanghub
covers: [R7]
sources: [_bmad-output/initiative-thanghub/prd-thanghub/prd-thanghub.md, _bmad-output/initiative-thanghub/tickets/epic-hoc-tieng-anh/prd-epic-hoc-tieng-anh/prd-epic-hoc-tieng-anh.md]
companions: [_bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md, _bmad-output/initiative-thanghub/tickets/epic-hoc-tieng-anh/prd-epic-hoc-tieng-anh/prd-epic-hoc-tieng-anh.md]
after: []
refined: true
risk: medium
---

# Học tiếng Anh

## Description

Chủ dự án gõ một đoạn văn tự do về các lỗi tiếng Anh cần ôn; AI tách từng lỗi và sinh bài ôn có công thức, diễn giải và 10 câu trắc nghiệm. Mỗi lỗi thành một task, 4–5 task thành một buổi 22:00 trên Lịch có nhắc, và task chỉ Done khi làm đạt 8/10. Từ vựng được tổng hợp thành flashcard. Menu có nhóm cha Học tập chứa Sách và Học tiếng Anh.

## Outcome

Chủ dự án ôn lại lỗi tiếng Anh mỗi tối mà không phải tự lên lịch hay tự soạn bài (OKR-1 và OKR-3 của PRD cha).

## Requirements

- R1 (parent R7; E07-FR-01): Chủ dự án thấy nhóm Học tập trong menu gồm Sách và Học tiếng Anh; Sách mở được như trước.
- R2 (parent R7; E07-FR-02, E07-FR-03, E07-FR-04): Chủ dự án gửi một đoạn văn tự do mô tả các lỗi; AI tách từng lỗi và sinh bài ôn gồm tên lỗi, diễn giải dễ hiểu, công thức ngữ pháp và lưu ý, ví dụ đúng và sai, 10 câu trắc nghiệm có đáp án và giải thích, lưu vào database và xem lại được; khi AI lỗi, ghi chú vẫn được lưu và thử lại được.
- R3 (parent R7; E07-FR-05, E07-FR-06, E07-FR-07): Mỗi lỗi sinh đúng một task ôn; các task gom 4–5 một buổi, đặt thành sự kiện 22:00 trên Lịch, và chủ dự án nhận nhắc trong app đúng giờ.
- R4 (parent R7; E07-FR-08, E07-FR-09): Từ task ôn, chủ dự án đọc công thức, làm 10 câu trắc nghiệm và nộp; đúng từ 8/10 thì task tự thành xong, dưới 8 thì thấy đáp án đúng kèm giải thích và làm lại được.
- R5 (parent R7; E07-FR-10): Module Task không cho đổi trạng thái của task ôn sang trạng thái xong bằng tay, từ bảng, board, trợ lý chat hay API.
- R6 (parent R7; E07-FR-11, E07-FR-13): Chủ dự án gửi từ vựng bằng văn bản tự do, hệ thống tạo flashcard lưu database (không sinh task), và chủ dự án xem, tìm, sửa, xóa flashcard.
- R7 (parent R7; E07-FR-12): Ảnh flashcard lấy được thì lưu trên Cloudflare R2 và hiện trên thẻ. Hoãn, nợ kỹ thuật (xem Parked).
- R8 (parent R7, OKR-1): Ghi chú lỗi, flashcard và lần nộp bài mang thời điểm tạo để đếm được số ngày có ghi nhận.
- R9 (parent R7): Mỗi lần nộp bài lưu điểm, để biết một task ôn phải làm lại bao nhiêu lần.

## Constraints

- C1 Giờ nhập và hiện theo Asia/Ho_Chi_Minh, lưu UTC; ID UUID v7; bảng tiền tố `eng_`; module `english` (arch-spine AD-1, AD-3).
- C2 Mọi API cần xác thực, lỗi theo RFC 9457 kèm `field` (INV-2); khóa AI nằm ở secret store, không trong repo (INV-4).
- C3 Nhắc qua `ReminderService` dùng chung, chỉ kênh trong app (AD-5).
- C4 Bài ôn do AI sinh phải qua kiểm cấu trúc trước khi lưu: đủ 10 câu, mỗi câu đúng một đáp án; bài hỏng không lưu và cho thử lại.

## Done when

- Gửi một đoạn có vài lỗi thì có bài ôn, mỗi lỗi một task và buổi 22:00 trên Lịch với nhắc đúng giờ trong app.
- Task ôn chỉ thành xong khi nộp bài đạt 8/10; thử đổi bằng tay ở bảng, board, trợ lý chat và API đều bị từ chối.
- Từ vựng gửi vào thành flashcard xem lại được, không sinh task.
- Đọc được từ dữ liệu số ngày có ghi chú, flashcard hoặc lần làm bài mới (OKR-1) và buổi ôn nhắc đúng giờ ±1 phút từ log nhắc sẵn có (OKR-3).

## Boundaries

- Không gồm ôn giãn cách, nút đã nhớ/chưa nhớ, phát âm, flashcard kiểu chấm điểm, ảnh flashcard (hoãn).
- Touch point: module Task — tạo task và khóa trạng thái xong; owner: epic-task-kieu-notion
- Touch point: module Lịch và `ReminderService` — tạo sự kiện buổi ôn và nhắc; owner: epic-lich-nhac-viec
- Touch point: menu — nhóm Học tập chứa trang Sách; owner: epic-sach-can-doc
- Must not change: Sách mở được như trước; task thường vẫn đổi trạng thái tự do.

## References

- parent — _bmad-output/initiative-thanghub/initiative-thanghub.md, Requirements R7
- prd — _bmad-output/initiative-thanghub/prd-thanghub/prd-thanghub.md, E07 và UJ-4
- prd-epic — _bmad-output/initiative-thanghub/tickets/epic-hoc-tieng-anh/prd-epic-hoc-tieng-anh/prd-epic-hoc-tieng-anh.md
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md (AD-1, AD-3, AD-5)

## Notes

- Assumption: "xong" là trạng thái có cờ xong của cột Status (cột chọn do chủ dự án tự sửa, story 5.2), không phải tên "Done" cố định; khóa theo cờ này.
- Assumption: 22:00 là giờ Asia/Ho_Chi_Minh; diễn giải bằng tiếng Việt, ví dụ tiếng Anh.
- Open question: module `english` tạo task, tạo sự kiện lịch và khóa trạng thái xong thế nào mà giữ luật AD-1 (module chỉ phụ thuộc `core`, ArchUnit kiểm trong CI)? Người build S2 chốt trong plan (có checkpoint), hoặc Winston `arch-epic` nếu chủ dự án muốn; chặn story 2 và 3.
- Decision: 2026-12-06 nhận nguyên Chunky story slice map của prd-epic (S1–S4); story S5 không tạo entry, ghi ở Parked.
- Decision: 2026-12-06 ngưỡng đạt 8/10 thay ý ban đầu "đúng hết"; từ vựng không sinh task; bỏ ôn giãn cách; chi phí AI do chủ dự án tự nạp tiền API, không đặt trần trong app.
- Decision: 2026-12-06 hobby: không làm UX và kiến trúc riêng cho epic; ux-system của initiative đủ cho giao diện.
- Parked: R7 ảnh flashcard (E07-FR-12): nợ kỹ thuật chưa làm ngay; cần chọn nguồn ảnh (tạo hoặc tìm) trước; 2026-12-06 chủ dự án đồng ý.

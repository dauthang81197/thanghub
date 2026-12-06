---
id: 3
type: story
title: "Chủ dự án làm trắc nghiệm, đạt 8/10 thì task ôn mới xong"
parent: epic-hoc-tieng-anh
covers: [R4, R5, R8, R9]
after: [2, '5.2']
refined: true
hitl: false
risk: high
---

# Chủ dự án làm trắc nghiệm, đạt 8/10 thì task ôn mới xong

## Description

Từ một task ôn, chủ dự án đọc công thức, làm 10 câu trắc nghiệm và nộp; đạt 8/10 thì task tự thành xong, chưa đạt thì xem đáp án và làm lại. Module Task không cho đổi task ôn sang trạng thái xong bằng tay.

## Requirements

1. **Mở bài làm từ task** (R4 / E07-FR-08)
   **Given** một task ôn trong module Task
   **When** chủ dự án mở nó
   **Then** thấy diễn giải, công thức, lưu ý và 10 câu trắc nghiệm của bài ôn

2. **Đạt 8/10 thì task xong** (R4 / E07-FR-09)
   **Given** chủ dự án làm đúng 8 trong 10 câu
   **When** nộp bài
   **Then** thấy điểm 8/10 và task chuyển sang trạng thái xong
   **And** trạng thái xong là trạng thái đầu tiên có cờ xong theo thứ tự trong cột Status

3. **Dưới 8/10 thì làm lại** (R4 / E07-FR-09)
   **Given** chủ dự án làm đúng 7 trong 10 câu
   **When** nộp bài
   **Then** task giữ nguyên trạng thái, thấy những câu sai kèm đáp án đúng và lời giải thích
   **And** bấm làm lại thì thấy cùng 10 câu, thứ tự câu và đáp án được xáo

4. **Mỗi lần nộp lưu điểm** (R9, R8 / OKR-1)
   **Given** chủ dự án nộp ba lần với 6, 7 và 9 câu đúng
   **When** xem lịch sử của task
   **Then** thấy ba lần với điểm 6, 7, 9 và thời điểm nộp
   **And** đếm được ngày có lần làm bài bằng truy vấn trên thời điểm nộp

5. **Server chấm bài** (R4, R5 / E07-FR-09)
   **Given** trình duyệt gửi đáp án
   **When** gửi kèm điểm hoặc cờ xong tự khai
   **Then** server bỏ qua phần tự khai
   **And** điểm do server chấm từ đáp án đã lưu

6. **Khóa đổi sang xong bằng tay** (R5 / E07-FR-10)
   **Given** một task ôn chưa xong
   **When** chủ dự án đổi trạng thái sang trạng thái xong từ bảng, trợ lý chat hoặc API
   **Then** bị từ chối với lỗi RFC 9457 kèm `field` `status`, task giữ nguyên
   **And** giao diện nói rõ cần làm bài đạt 8/10

7. **Khóa theo cờ xong, không theo tên** (R5 / E07-FR-10)
   **Given** chủ dự án đánh dấu thêm trạng thái "Review" là xong
   **When** đổi task ôn sang "Review"
   **Then** bị từ chối như với "Done"
   **And** bỏ cờ xong của "Done" thì task đạt bài chuyển sang trạng thái có cờ xong còn lại

8. **Trạng thái khác và task thường vẫn tự do** (R5 / E07-FR-10)
   **Given** task ôn và một task thường
   **When** đổi sang trạng thái chưa xong như Đang làm, và đổi task thường sang xong
   **Then** đều được
   **And** không có khóa nào ngoài việc đổi task ôn sang xong

9. **Chưa có trạng thái xong nào** (R4 / E07-FR-09)
   **Given** cột Status không có trạng thái nào mang cờ xong
   **When** chủ dự án nộp bài đạt 8/10
   **Then** điểm vẫn được lưu và báo cần đánh dấu một trạng thái xong ở Task
   **And** không đổi task sang trạng thái nào khác

10. **Xác thực và lỗi** (R4 / C2)
   **Given** API làm bài
   **When** gọi không có đăng nhập, hoặc nộp thiếu đáp án
   **Then** trả 401, hoặc lỗi RFC 9457 kèm `field`

11. **Giao diện và trạng thái** (R4 / E07-FR-08)
   **Given** màn làm bài
   **When** đang chấm, lỗi, đã qua, chưa qua
   **Then** mỗi trạng thái có chữ, đúng/sai không chỉ phân biệt bằng màu
   **And** làm được trên điện thoại

12. **Tài liệu chức năng** (R4, R5 / quy ước dự án)
   **Given** chức năng đã làm xong
   **When** mở trang /documentation
   **Then** mục Học tiếng Anh thêm phần làm trắc nghiệm, ngưỡng 8/10 và việc task ôn bị khóa Done, ghi số story 7.3

## Boundaries

- Không có: sinh bài ôn mới khi làm lại, chấm điểm tự luận, ôn giãn cách, nút đã nhớ/chưa nhớ.
- Must not change: cách đổi trạng thái, đánh dấu xong, xóa trạng thái của task thường (story 5.1, 5.2); đổi từ xong về chưa xong của task ôn vẫn tự do.
- Story 5.3 (kéo thả board) và 5.8 về sau phải qua cùng chỗ kiểm khóa, không tự đổi trạng thái đi đường khác.

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-hoc-tieng-anh/epic-hoc-tieng-anh.md, Requirements, Constraints C1-C4
- prd — _bmad-output/initiative-thanghub/tickets/epic-hoc-tieng-anh/prd-epic-hoc-tieng-anh/prd-epic-hoc-tieng-anh.md
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md; _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md#component-patterns, #state-patterns
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md (AD-1, AD-3, quy ước thời gian, lỗi API)
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md#interaction-primitives

## Notes

- Assumption: task ôn đã xong vẫn làm lại bài được và đổi ngược về chưa xong được; chỉ bước sang trạng thái xong bị chặn.
- Assumption: làm lại dùng đúng bộ 10 câu đã lưu, chỉ xáo thứ tự.
- High risk: một check ngoài tiêu chí là thử đường đi cuối: đổi trạng thái qua trợ lý chat (`TaskAssistant`) cũng bị khóa, vì đây là đường đổi dễ sót nhất.
- Từ 7.1: GET /api/v1/english/lessons/{id} trả cả correctIndex và giải thích để xem lại bài; màn làm bài của 7.3 không được hiện đáp án trước khi nộp, và server phải chấm bằng đáp án đã lưu.
- Từ 7.2: eng_lesson.task_id nối bài ôn với task; cổng cho 7.3 đặt ở core/study cạnh StudyTasks, Task cài hoặc english cài tùy hướng hỏi; tên task dạng 'Ôn tiếng Anh: <lỗi>'.

---
id: 1
type: story
title: "Chủ dự án ghi lỗi tiếng Anh bằng văn bản tự do và xem bài ôn do AI sinh"
parent: epic-hoc-tieng-anh
covers: [R1, R2, R8]
after: ['1.1']
refined: true
hitl: false
risk: medium
---

# Chủ dự án ghi lỗi tiếng Anh bằng văn bản tự do và xem bài ôn do AI sinh

## Description

Chủ dự án gửi một đoạn văn tự do về các lỗi tiếng Anh và xem lại từng bài ôn do AI sinh, trong trang Học tiếng Anh thuộc nhóm menu Học tập. Story này dựng module `english`, cách gọi AI và nhóm menu mà 7.2, 7.3 và 7.4 dùng tiếp.

## Requirements

1. **Nhóm menu Học tập** (R1 / E07-FR-01)
   **Given** chủ dự án đã đăng nhập
   **When** nhìn menu trên máy tính và điện thoại
   **Then** thấy nhóm Học tập gồm Sách và Học tiếng Anh
   **And** mở Sách thì ra đúng trang sách như trước, đường dẫn `/books` vẫn dùng được
   **And** nhóm cho thấy mục đang mở

2. **Gửi đoạn lỗi tự do** (R2 / E07-FR-02)
   **Given** trang Học tiếng Anh có một ô nhập văn bản, không có form nhiều trường
   **When** chủ dự án gõ "I have went to school. He don't like coffee. I'm agree with you" rồi gửi
   **Then** ghi chú được lưu ngay và hiện đang xử lý
   **And** sau khi AI xong thấy ba bài ôn, mỗi lỗi một bài

3. **Nội dung một bài ôn** (R2 / E07-FR-03)
   **Given** một bài ôn đã sinh
   **When** chủ dự án mở nó
   **Then** thấy tên lỗi, diễn giải dễ hiểu bằng tiếng Việt, công thức ngữ pháp kèm lưu ý, ví dụ đúng và sai bằng tiếng Anh
   **And** thấy đúng 10 câu trắc nghiệm, mỗi câu có đúng một đáp án đúng và lời giải thích

4. **Bài ôn còn sau khi tải lại** (R2 / E07-FR-03)
   **Given** ba bài ôn đã sinh
   **When** tải lại trang hoặc đăng nhập lại
   **Then** ba bài vẫn còn, bài mới nhất ở đầu danh sách
   **And** nội dung bài không bị AI sinh lại hay đổi

5. **Chỉ lưu bài đạt cấu trúc** (R2 / C4)
   **Given** AI trả một bài chỉ có 8 câu hoặc có câu không có đáp án đúng nào
   **When** hệ thống kiểm bài
   **Then** bài đó không được lưu
   **And** ghi chú vẫn còn, báo rõ bài chưa sinh được và cho thử lại

6. **AI lỗi không mất ghi chú** (R2 / E07-FR-04)
   **Given** AI hết hạn mức, quá thời gian hoặc mất mạng khi xử lý
   **When** chủ dự án gửi đoạn lỗi
   **Then** ghi chú vẫn được lưu và hiện ở trạng thái chưa có bài ôn, thử lại
   **And** bấm thử lại thì sinh được bài, không tạo bài trùng

7. **Đoạn không có lỗi nào** (R2 / E07-FR-02)
   **Given** chủ dự án gửi đoạn "hôm nay trời đẹp" không chứa lỗi tiếng Anh
   **When** AI không tách được lỗi nào
   **Then** báo không tìm thấy lỗi để ôn
   **And** không tạo bài ôn nào

8. **Đếm được ngày có ghi nhận** (R8 / OKR-1)
   **Given** ghi chú và bài ôn được tạo vào hai ngày khác nhau (giờ Việt Nam)
   **When** đếm số ngày có bản ghi tiếng Anh mới bằng truy vấn trên thời điểm tạo
   **Then** ra đúng hai ngày
   **And** thời điểm lưu UTC, ngày tính theo Asia/Ho_Chi_Minh

9. **Xác thực, lỗi và khóa AI** (R2 / C2)
   **Given** API của module và khóa AI
   **When** gọi không có đăng nhập, hoặc gửi ghi chú rỗng
   **Then** trả 401 khi chưa đăng nhập, và lỗi RFC 9457 kèm `field` khi ghi chú rỗng
   **And** khóa AI chỉ đến từ biến môi trường, không có trong repo hay log

10. **Giao diện và trạng thái** (R2 / E07-FR-02)
   **Given** trang Học tiếng Anh
   **When** đang tải, đang xử lý, lỗi, chưa có bài nào
   **Then** mỗi trạng thái có thông báo bằng chữ, không chỉ màu
   **And** dùng được trên điện thoại

11. **Ranh giới module** (R2 / C1)
   **Given** module `english` mới
   **When** chạy kiểm tra kiến trúc trong CI
   **Then** vẫn xanh, module `english` chỉ phụ thuộc `core`

12. **Tài liệu chức năng** (R1, R2 / quy ước dự án)
   **Given** chức năng đã làm xong
   **When** mở trang /documentation
   **Then** có mục Học tiếng Anh nêu cách ghi lỗi và xem bài ôn, ghi số story 7.1
   **And** phần buổi ôn, trắc nghiệm, flashcard ghi là sắp làm

## Boundaries

- Không có: task, sự kiện Lịch và nhắc (7.2), làm trắc nghiệm và khóa Done (7.3), flashcard và từ vựng (7.4), ảnh.
- Must not change: trang Sách và đường `/books`; các mục menu khác.

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-hoc-tieng-anh/epic-hoc-tieng-anh.md, Requirements, Constraints C1-C4
- prd — _bmad-output/initiative-thanghub/tickets/epic-hoc-tieng-anh/prd-epic-hoc-tieng-anh/prd-epic-hoc-tieng-anh.md
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md; _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md#component-patterns, #state-patterns
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md (AD-1, AD-3, quy ước thời gian, lỗi API)

## Notes

- Assumption: bài ôn viết diễn giải bằng tiếng Việt, ví dụ tiếng Anh; sai thì chủ dự án sửa prompt qua một story riêng.
- Assumption: số lựa chọn mỗi câu để người build chọn; mỗi câu có đúng một đáp án đúng.
- Assumption: chưa có xóa hay sửa bài ôn trong story này.

---
type: epic
title: "Chủ dự án quản lý task trong bảng và board kiểu Notion, được nhắc hạn và thấy task trên lịch."
parent: initiative-thanghub
covers: [R3]
sources: [_bmad-output/initiative-thanghub/prd-thanghub/prd-thanghub.md]
companions: [_bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md, _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md, _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md]
after: []
refined: true
risk: high
---

# Task kiểu Notion

## Description

Chủ dự án quản lý việc cần làm trong một bảng task giống database của Notion: cột sửa được, board kéo thả, nhắc trước hạn, và task nằm trên lịch cạnh sự kiện.

## Outcome

Chủ dự án dùng được chuyên mục này hằng ngày.

## Requirements

- R1 (parent R3; ảnh Notion 2026-12-03): Chủ dự án tạo, sửa ngay trong bảng và xóa task trong một bảng task chung với các cột Task name, Status, Tags, Start date, Due date (ngày, giờ tùy chọn), Priority, Task type, Description (chữ), Effort level; task mới nhận trạng thái đứng đầu danh sách Status (khởi đầu là Not started) và còn nguyên sau khi tải lại.
- R2 (parent R3): Chủ dự án thêm, đổi tên, đổi màu và xóa giá trị của mọi cột chọn, kể cả Status, sắp lại thứ tự chúng, và đánh dấu những trạng thái nào tính là xong; xóa giá trị đang có task dùng thì phải chọn giá trị thay thế trước, cột được để trống thì chọn "để trống" cũng được; giá trị khởi đầu như ảnh: Not started, In progress, Done (xong); Low, Medium, High; Small, Medium, Large; Feature request.
- R3 (parent R3): Chủ dự án thêm cột riêng kiểu chữ, số, chọn một, chọn nhiều, ngày giờ, checkbox hoặc link, đổi tên và xóa chúng; mọi cột trừ Task name ẩn hoặc hiện được, cột có sẵn không đổi tên, không xóa.
- R11 (parent R3; yêu cầu 2026-12-04): Chủ dự án sắp lại thứ tự mọi cột trừ Task name, và đổi kiểu cột riêng đã tạo; giá trị không chuyển được thì app báo số task bị ảnh hưởng và chỉ bỏ sau khi chủ dự án xác nhận.
- R4 (parent R3): Chủ dự án lọc, sắp xếp và tìm task trong bảng; app nhớ lựa chọn gần nhất.
- R5 (parent R3): Chủ dự án xem board nhóm theo Status và kéo thả thẻ để đổi trạng thái.
- R6 (parent R3, R5; OKR-3): Mỗi task chọn mức nhắc riêng (không nhắc, đúng hạn, trước 10 phút, 30 phút, 1 giờ, 1 ngày); hạn không ghi giờ tính là 09:00; nhắc hiện trên chuông đúng giờ ±1 phút; task ở trạng thái xong không nhắc; đổi hạn, đổi mức, hoàn thành hay xóa task thì nhắc chưa đến đổi hoặc bỏ theo.
- R7 (parent R3, R5): Trang Lịch hiện task cạnh sự kiện (lưới thay danh sách sắp tới), tại Due date (không có thì Start date); task đã xong gạch ngang; bấm vào task thì mở task đó.
- R8 (parent R5): Trang Lịch có lưới tháng hiện cả sự kiện và task theo cùng quy tắc ngày của R7, chuyển được giữa các tháng.
- R10 (parent R5; yêu cầu 2026-12-04): Trang Lịch dùng kiểu xem giống Google Calendar với Tháng, Tuần, Ngày; có tóm tắt số sự kiện hôm nay, số task đến hạn hôm nay chưa xong và số task quá hạn chưa xong; bấm một ngày hay khung giờ thì tạo được sự kiện hoặc task; bấm task thì sang module Task.
- R9 (OKR-1, OKR-3): Mỗi task lưu thời điểm tạo để đếm ngày có ghi nhận, kể cả khi task đã bị xóa; nhắc của task lưu giờ đáng nhắc và giờ hiện như nhắc lịch.

## Constraints

- C1 Module task có bảng tiền tố task_, ID UUID v7, chỉ phụ thuộc core; task và calendar không phụ thuộc nhau (arch-spine AD-1, AD-3).
- C2 Giờ nhập và hiện theo Asia/Ho_Chi_Minh, lưu UTC; mọi API cần xác thực, lỗi RFC 9457 kèm field (INV-2).
- C3 Nhắc dùng ReminderService ở core, chỉ kênh trong app (AD-5).
- C4 Giao diện theo cấu trúc features và thành phần dùng chung hiện có của frontend, dùng được trên điện thoại, sáng và tối (ux-system-thanghub).

## Done when

- Tạo task với đủ cột như ảnh, thêm một cột riêng và một trạng thái mới, kéo thả trên board; tải lại vẫn còn.
- Đặt hạn và mức nhắc cho một task thì thấy nhắc đúng giờ ±1 phút (OKR-3).
- Task có hạn xuất hiện trong danh sách và lưới tháng ở trang Lịch.
- Đọc được từ dữ liệu số ngày có task mới (OKR-1), kể cả khi đã xóa task.

## Boundaries

- Không gồm cộng tác nhiều người, nhiều dự án, view My Tasks, view tự tạo và lưu.
- Không gồm trang và soạn nội dung bằng khối; Description chỉ là chữ.
- Không gồm gửi email hay nhập dữ liệu từ Notion.

## References

- parent — _bmad-output/initiative-thanghub/initiative-thanghub.md, Requirements R3, R5
- prd — _bmad-output/initiative-thanghub/prd-thanghub/prd-thanghub.md
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md (AD-1, AD-3, AD-5)
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md

## Notes

- Assumption: Task name được để trống như các dòng trống trong ảnh.
- Assumption: Mức nhắc dùng đúng các mức của sự kiện lịch.
- Assumption: Task name luôn hiện, không ẩn được.
- Decision: 2026-12-03 mức hobby, không viết prd-epic; chủ dự án chốt trực tiếp các điểm sản phẩm (OQ-4).
- Decision: 2026-12-03 phạm vi là bảng task như ảnh; trang và khối nội dung kiểu Notion không làm lần này.
- Decision: 2026-12-03 một bảng task chung, không chia dự án; view My Tasks trong ảnh không cần.
- Decision: 2026-12-03 view có sẵn (bảng, board theo Status, lưới tháng), không tự tạo và lưu view riêng.
- Decision: 2026-12-03 tự thêm cột được với kiểu chữ, số, chọn một, chọn nhiều, ngày giờ, checkbox, link; cột có sẵn chỉ ẩn hiện.
- Decision: 2026-12-03 giá trị mọi cột chọn sửa được, kể cả Status.
- Decision: 2026-12-03 nhắc hạn chọn riêng từng task; một lưới lịch tháng chung ở trang Lịch hiện sự kiện và task; task nằm ở ngày hạn.
- Decision: 2026-12-03 xóa giá trị đang có task dùng thì bắt chọn giá trị thay thế rồi mới xóa.
- Decision: 2026-12-03 chủ dự án duyệt cách chia 5 story trong một epic, sửa lỗi nhắc dùng chung nằm trong story nhắc hạn.
- Decision: 2026-12-04 tách story sửa giá trị cột khỏi story cột riêng và ẩn hiện; epic còn 6 story.
- Decision: 2026-12-04 sửa giá trị và cột bằng cách bấm tiêu đề cột; điện thoại có nút trên trang Task.
- Decision: 2026-12-04 nhiều trạng thái tính là xong được, kể cả không trạng thái nào.
- Decision: 2026-12-04 task mới nhận trạng thái đứng đầu danh sách; đổi thứ tự bằng nút lên, xuống.
- Decision: 2026-12-04 xóa giá trị đang dùng ở cột được để trống thì chọn "để trống" được; Status phải chọn trạng thái khác.
- Decision: 2026-12-04 trang Lịch làm giống Google Calendar: Tháng, Tuần, Ngày; tạo được sự kiện hoặc task từ lịch; tóm tắt gồm hôm nay và quá hạn.
- Decision: 2026-12-04 đưa story Lịch lên làm ngay sau story sửa giá trị cột, trước cột riêng, lọc, board và nhắc hạn.
- Decision: 2026-12-04 cột đã ẩn thì ẩn ở bảng, thẻ và hộp sửa; lựa chọn ẩn hiện chung cho mọi máy; xóa cột riêng có dữ liệu thì xác nhận rồi xóa hẳn.
- Decision: 2026-12-04 thêm sắp thứ tự cột và đổi kiểu cột (R11), tách thành story 8 ngay sau story 6; giá trị không chuyển được thì báo số lượng rồi bỏ khi được xác nhận.
- Parked: trang và khối nội dung (phần còn lại của parent R3), nhiều dự án, view tự lưu, nhập từ Notion.
- Source conflict: initiative R3 và PRD E03 ghi trang và khối nội dung — quyết định 2026-12-03 để phần đó lại sau.

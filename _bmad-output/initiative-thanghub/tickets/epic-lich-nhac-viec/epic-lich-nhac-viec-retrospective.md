---
epic: epic-lich-nhac-viec
date: 2026-12-03
verdict: accepted-with-open-items
criteria: declared
headless: false
---

# Retrospective: Lịch và nhắc việc

## Epic summary

- Ticket: 4.1 (sự kiện và nhắc trong app) `done`; 4.2 (lặp, sửa, xóa) `done`. Không ticket nào còn dở hay còn `built`.
- Người dùng không nêu điểm cần soi riêng; chọn review diff bằng subagent.
- Phạm vi commit: 4.1 = `eaa946c..f71e636` (loại `0e4f61b`, sửa UI của phiên khác, không thuộc epic) gồm `4ad7119`, `f71e636`; 4.2 = `f71e636..cdfa4d2` gồm `cdfa4d2`. `14b3de6` chỉ đổi trạng thái nên cắt.
- Diff code của epic: `git diff 0e4f61b cdfa4d2 -- backend frontend`.
- Bằng chứng có: file epic, hai story, hai plan, `tickets.toml`, commit, phiên chat chứa review 4.1 và toàn bộ 4.2. Thiếu: log phiên build 4.1; không có run folder.
- Retro epic trước (`epic-sach-can-doc`): không có file.

## Findings

Nguồn lens: AD = adversarial, EC = edge-case, VG = verification-gap. "Đã đối chiếu" nghĩa là mình đọc lại code; chỗ nào tái hiện khi chạy thật thì ghi rõ.

### Chỗ giao nhau giữa 4.1 và 4.2

| # | Phát hiện | Nguồn | Xử lý | Ngăn lần sau |
|---|---|---|---|---|
| F1 | Xóa hoặc dời sự kiện khi nhắc đang hiện: nhắc đó vẫn hoãn được và hiện lại với tên, giờ cũ. `cancel` chỉ đóng nhắc đang hoãn tại lúc hủy; `snooze` chỉ kiểm `isShowing` ([ReminderService](../../../../backend/src/main/java/com/thanghub/core/reminder/ReminderService.java)) | AD, EC, VG; đã đối chiếu | fix now | Tiêu chí hủy phải nêu cả hành động còn làm được sau khi hủy |
| F2 | `snooze` chạy đồng thời với sửa hoặc xóa: `closeSnoozed` không thấy dòng chưa commit nên nhắc hoãn sống sót ([ReminderRepository](../../../../backend/src/main/java/com/thanghub/core/reminder/ReminderRepository.java)) | AD, EC; đã đối chiếu bằng đọc code, chưa tái hiện | fix now (cùng F1) | `cancel` khóa mọi nhắc chưa xem của nguồn trước |
| F3 | Chỉ sửa tên: nhắc đang hoãn được giữ nhưng vẫn mang tên cũ (`retitleNeverShown`) | AD, EC; tái hiện khi chạy thật (dòng "Daily" còn nguyên sau khi đổi thành "Renamed") | fix now | Test phải kiểm cả nội dung, không chỉ số dòng |
| F4 | Xóa sự kiện là xóa hẳn dòng `cal_event`, mất `created_at` mà 4.1 lưu để đếm ngày có ghi nhận (epic R7, OKR-1) ([CalendarService](../../../../backend/src/main/java/com/thanghub/calendar/CalendarService.java)) | AD; đã đối chiếu | fix now, cần chủ dự án chọn cách giữ | Story thêm xóa phải rà yêu cầu đo lường của story trước |
| F5 | Sự kiện bắt đầu sau hơn 30 ngày không có dòng nào nên không sửa, xóa được (R2); chuỗi hằng tháng cách 31 ngày cũng vắng khoảng một ngày ([4.2 plan](tickets/story-chu-du-an-at-su-kien-lap-sua-va-xoa-su-kien-plan.md), Review Triage Log) | AD; đã đối chiếu | fix now, cần quyết định giao diện | Khi thao tác chỉ vào được từ một danh sách có lọc, tiêu chí phải nói về mục ngoài bộ lọc |
| F6 | Sau khi app tắt, lần kế đã qua giờ nhắc nhưng sự kiện chưa diễn ra (ví dụ nhắc trước 1 ngày) bị bỏ qua | AD; đã đối chiếu | defer, câu hỏi mở Q1 | — |
| F7 | Việc lên nhắc lần kế nằm trong giao dịch quét chung: một chuỗi gây lỗi làm cả đợt rollback, lặp mãi | AD, EC; đã đối chiếu, chưa có đường gây lỗi cụ thể | defer, làm trước khi epic task dùng chung | Đưa vào kiến trúc của epic task |
| F8 | Chuỗi lặp để lâu chất nhiều nhắc giống nhau trên chuông, không có "đã xem tất cả" | AD | defer, câu hỏi mở Q2 | — |

### Giao diện

| # | Phát hiện | Nguồn | Xử lý |
|---|---|---|---|
| F9 | Xóa thành công nhưng nạp lại lỗi: dòng đã xóa còn đó, nút xác nhận bị khóa ([CalendarPage](../../../../frontend/src/CalendarPage.tsx)) | AD, EC; đã đối chiếu | fix now |
| F10 | Hết phiên (phát hiện bởi chuông chạy nền) đưa về Đăng nhập, mất nội dung đang gõ trong hộp thoại; do bản sửa `f71e636` | AD; đã đối chiếu | fix now |
| F11 | Hai lần nạp danh sách chồng nhau: câu trả lời cũ có thể đè câu mới | EC | defer |
| F12 | Nút "Sửa", "Xóa" của các lần trong một chuỗi trùng tên truy cập | AD | defer |

### Khoảng trống kiểm chứng (VG)

| # | Chưa có test | Xử lý |
|---|---|---|
| F13 | Chỉ đổi mức nhắc, hoặc chỉ đổi kiểu lặp, thì lên lại nhắc | fix now |
| F14 | Sửa chỉ tên đúng lúc job đang quét chuỗi | fix now |
| F15 | Lưu chuỗi bắt đầu trong quá khứ không hiện cảnh báo; sửa giờ hoặc mức nhắc làm hiện cảnh báo | fix now |
| F16 | Câu xác nhận xóa cả chuỗi | fix now |

### Chấp nhận như hiện tại

- PUT thiếu `repeat` hoặc `lead` lấy mặc định của tạo mới (AD): client duy nhất luôn gửi đủ.
- Sửa từ tab cũ ghi đè thay đổi mới hơn (EC): một người dùng.
- Chuông chậm cập nhật tối đa 20 giây sau khi sửa, xóa (AD).
- Mạng chậm hơn 20 giây, hộp thoại lưu chậm đóng nhầm (EC): đã bỏ ở review 4.1 vì hiếm.
- `plan` và `schedule` đọc đồng hồ hai lần; người giữ khóa rollback thì chuỗi mất nhắc chờ (AD, EC): cửa sổ rất hẹp; sẽ tự hết nếu làm F7 kèm bước đối soát.
- Scan đang hiện lại một nhắc hoãn đúng lúc hủy thì nhắc đó vẫn hiện (EC): nó đã đến hạn trước khi hủy xong.
- Quét mỗi 15 giây thay vì mỗi phút (epic C2): chặt hơn yêu cầu.
- OKR-3 đo giờ máy chủ cho nhắc hiện: quyết định của chủ dự án trong review 4.1 ([4.1 plan](tickets/story-chu-du-an-tao-su-kien-va-thay-nhac-ung-gio-trong-app-plan.md)).

### Góc nhìn toàn epic

- **Kiến trúc:** `calendar` chỉ phụ thuộc `core` (`UuidV7`, `ApiProblem`, `ReminderService`, `ReminderFirstDelivered`); chiều ngược lại đi bằng sự kiện Spring. `ArchitectureTest` xanh ở lần verify cuối. Soi bằng import và test, không chạy công cụ đồ thị phụ thuộc.
- **Trùng lặp:** hàm `fail()` đọc lỗi RFC 9457 có ba bản (`expenseApi.ts`, `bookApi.ts`, `calendarApi.ts`), và `FieldError` vẫn nằm ở `expenseApi.ts` dù lịch và sách dùng. Defer: gom khi thêm module task.
- **Kích thước:** `CalendarPage.tsx` 390 dòng gồm trang, dòng sự kiện và form; `CalendarReminderIntegrationTest.java` 617 dòng gộp test của `core/reminder` và `calendar`. Chưa phải god class; nên tách test nhắc về `core` trước epic task.
- **Đối chiếu spec:** 4.2 thêm `ReminderService.retitle` ngoài ranh giới "chỉ thêm việc lên nhắc lần kế"; đã ghi lý do trong [4.2 plan](tickets/story-chu-du-an-at-su-kien-lap-sua-va-xoa-su-kien-plan.md). R1, R3, R4, R5, R6 đạt; R2 hụt ở F5; R7 hụt ở F4.

### Bài học quy trình

- 4.1 tự review trong phiên rồi push và deploy ([4.1 plan](tickets/story-chu-du-an-tao-su-kien-va-thay-nhac-ung-gio-trong-app-plan.md), Review Triage Log; commit `4ad7119`). Review độc lập sau đó ra 31 mục sửa, gồm trang Lịch bị tô đỏ đã nằm trên server.
- 4.2 được review độc lập mức quick (5 mục sửa), review toàn epic vẫn tìm thêm F1–F3 ở chỗ giao nhau với 4.1.
- Push vào `main` là deploy thật; `cdfa4d2` lên server trước khi có ai xem giao diện.
- Thiếu log phiên build 4.1 nên không phân tích vì sao self-review sót.

## Behavior verification

Chạy jar của bản cuối trên máy, PostgreSQL 16 tạm trong Docker, phiên đăng nhập gieo thẳng vào DB tạm, job quét và đồng hồ thật. Container và tiến trình đã tắt sau khi chạy. Log app không có dòng ERROR.

| Luồng | Quan sát |
|---|---|
| Không token | 401 |
| Tạo sự kiện hằng ngày | 201; 30 dòng từ 03/12 đến 01/01 |
| Đến giờ | nhắc hiện sau 12,8 giây; nhắc ngày hôm sau đã được lên lịch |
| Hoãn | rời danh sách |
| Đổi tên khi đang hoãn | nhắc chờ đổi tên; nhắc hoãn giữ tên cũ (F3) |
| Dời giờ, đổi sang hằng tuần | nhắc hoãn bị đóng, nhắc chờ theo giờ mới; 5 lần trong 30 ngày |
| Xóa, xóa lại | 204 rồi 404; không còn nhắc chờ |
| App tắt qua giờ nhắc | bật lại thì nhắc hiện, trễ 17 giây (chỉ tắt ngắn) |

Chưa chạy: giao diện trên trình duyệt (chủ dự án xác nhận "ổn rồi" trên bản deploy, không kèm chi tiết), đăng nhập Google, F1 và F2.

## Previous-retro follow-through

Epic liền trước theo thứ tự (`epic-sach-can-doc`) không có file retrospective, nên không có gì để theo dõi.

## Action items

| # | Việc | Người nhận | Trạng thái |
|---|---|---|---|
| A1 | Hủy theo nguồn chặn cả hoãn sau đó, khóa nhắc chưa xem; nhắc hoãn đổi tên theo (F1, F2, F3) | `bmad-build` | đề xuất |
| A2 | Giữ ngày có ghi nhận khi xóa sự kiện (F4) | chủ dự án chọn, rồi `bmad-build` | đề xuất |
| A3 | Cách sửa, xóa sự kiện ngoài 30 ngày (F5) | Sofia (`bmad-agent-po`) viết story | đề xuất |
| A4 | Lỗi giao diện F9, F10 | `bmad-build` | đề xuất |
| A5 | Bổ sung test F13–F16 | `bmad-build` | đề xuất |
| A6 | Trước epic task: cô lập lỗi từng nhắc khi quét, tách test nhắc về `core` (F7) | Winston (`bmad-agent-architect`) | đề xuất |
| A7 | Story rủi ro vừa trở lên dùng review độc lập trước khi push | chủ dự án | đề xuất quy trình |
| A8 | Xem giao diện bằng mắt trước khi push vào `main` | chủ dự án | đề xuất quy trình |

A1, A4, A5 gộp được thành một story sửa lỗi.

## Decision records

| Quyết định | Plan, commit | Duyệt | File |
|---|---|---|---|
| Đo nhắc đúng giờ theo máy chủ | 4.1, `f71e636` | đã duyệt, đã ghi | [adr-do-nhac-dung-gio-theo-may-chu](../../../../docs/decisions/adr-do-nhac-dung-gio-theo-may-chu.md) |
| Lên nhắc lần kế trong giao dịch quét | 4.2, `cdfa4d2` | đã duyệt, đã ghi | [adr-len-nhac-ke-trong-giao-dich-quet](../../../../docs/decisions/adr-len-nhac-ke-trong-giao-dich-quet.md) |

## Acceptance verdict

**Accepted-with-open-items**, chủ dự án xác nhận ngày 2026-12-03. Tiêu chí lấy từ file epic.

| Done when | Kết quả |
|---|---|
| Tạo sự kiện lặp, thấy nhắc đúng giờ; `ReminderService` ở `core` | Đạt: test backend và lượt chạy thật (12,8 giây) |
| Sửa hoặc xóa thì nhắc chưa đến đổi hoặc mất; Đã xem, Hoãn hoạt động | Đạt ở đường chính; còn F1, F2, F3, F5 |
| Đọc được tỉ lệ đúng giờ (OKR-3) và số ngày có sự kiện mới (OKR-1) | OKR-3 đạt (giờ máy chủ); OKR-1 đếm thiếu sau khi xóa (F4) |

Không ticket nào dở. Test lần cuối trước commit `cdfa4d2`: 176 backend, 109 frontend xanh; pipeline xanh. Không phát hiện nào chặn dùng hằng ngày: F1 và F2 cần chủ động bấm hoãn trên nhắc của sự kiện đã đổi hoặc xóa.

## Open questions

- Q1: Sau khi app tắt, lần sắp diễn ra mà đã qua giờ nhắc có nên nhắc ngay không (F6)?
- Q2: Nhắc cũ của một chuỗi có nên tự đóng khi nhắc mới hiện không (F8)?
- Q3: OKR-1 đếm cả ngày tạo sự kiện đã bị xóa sau đó chứ (F4)?

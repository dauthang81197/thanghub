---
title: 'Chủ dự án xem việc trong ngày và lưới tháng gồm sự kiện và task'
type: feature
ticket: '5'
created: '2026-12-04'
status: built
baseline_revision: '0cebfbdd6fa49c15171b3d035a584341d81a18fc'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/initiative-thanghub/tickets/epic-task-kieu-notion/tickets/story-chu-du-an-xem-viec-trong-ngay-va-luoi-thang-gom-su-kien-va-t.md'
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md'
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Trang Lịch chỉ liệt kê sự kiện 30 ngày tới: không thấy task, không xem được tháng khác, không biết hôm nay có bao nhiêu việc.

**Approach:** Thay danh sách bằng lưới tháng kiểu Google Calendar gồm sự kiện và task, có tóm tắt hôm nay và quá hạn, tạo sự kiện hoặc task từ một ngày, bấm task thì mở nó ở module Task; theo 11 tiêu chí của story 5.5 (file story trong `context` là hợp đồng nghiệm thu).

## Boundaries & Constraints

**Always:** ngày giờ theo Asia/Ho_Chi_Minh; backend `calendar` và `task` không phụ thuộc nhau, frontend feature này không import feature kia (`app/` nối hai bên); sửa, xóa sự kiện và chuông nhắc giữ như hiện nay; task và sự kiện phân biệt được không chỉ nhờ màu; không dùng đỏ ngoài chi và xóa; chỉ `shared/` import MUI; JWT, RFC 9457 kèm `field`; không đổi schema; cập nhật `/documentation` và EXPERIENCE.md.

**Never:** kiểu xem Tuần, Ngày (5.7); kéo thả việc sang ngày khác; nhắc hạn task (5.4); lọc, board (5.3); đổi cách tính lần lặp; thêm thư viện lịch; đồng bộ Google Calendar.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Lấy sự kiện theo khoảng | `from`, `to` (ngày, tính cả hai đầu), quá khứ hay tương lai | mọi lần diễn ra trong khoảng, theo giờ; chuỗi lặp không có trước ngày đầu | ngày sai dạng: 400 `field=from`/`to`; `to` trước `from` hoặc quá 62 ngày: 400 `field=to`; thiếu một đầu: 400 |
| Không tham số | GET như cũ | 30 ngày tới, không đổi | — |
| Biên ngày | sự kiện 00:00 và 23:59 giờ Việt Nam | thuộc đúng ngày đó | — |
| Tạo task có tên, hạn | POST task kèm `title`, `due` | một task, Status đứng đầu, ghi mốc tạo | dữ liệu sai: 400 theo ô, không tạo gì |
| Tạo task không thân | POST như cũ | task trống, không đổi | — |
| Ngày của task | có due; chỉ start; không ngày | tại due; tại start; không hiện | — |
| Tóm tắt | sự kiện hôm nay; task chưa xong due hôm nay; due trước hôm nay | ba số đúng, không đổi khi chuyển tháng; task xong hay chỉ có start không tính | tải lỗi thì không hiện số 0 giả |
| Một bên lỗi | sự kiện hoặc task không tải được | bên kia vẫn hiện, băng lỗi có "Thử lại" | — |
| Mở task đã mất | link tới task đã xóa | trang Task báo "Task này không còn nữa" | — |
| Chưa đăng nhập | API mới | — | 401 |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/com/thanghub/calendar/CalendarController.java` -- `GET /api/v1/calendar/events` gọi `upcoming()`; `view(event, at)` dùng lại
- `.../calendar/CalendarService.java` -- `upcoming()` = `events.happeningBetween` + `Recurrence.between` (nửa mở `[from,to)`); tách phần chung cho khoảng bất kỳ; `LOCAL_ZONE`
- `.../task/TaskController.java`, `TaskService.java` -- `create()` không thân; `update` có `apply`, `text`, `moment` để dùng lại
- `backend/src/test/java/com/thanghub/calendar/CalendarReminderIntegrationTest.java`, `task/TaskIntegrationTest.java` -- mẫu test
- `frontend/src/features/calendar/{CalendarPage.tsx,api.ts,labels.ts,calendar.css,components/*}` -- `EventForm` (dùng `startDate` khi sửa), `EventRow` (chi tiết, sửa, xóa tại chỗ: dùng trong hộp thoại), `SavedNotice` (lời "ngoài 30 ngày tới" hết đúng); `CalendarPage.test.tsx` viết lại theo lưới
- `frontend/src/app/{App.tsx,routing.ts}` -- router nhỏ theo pathname; `navigate` cần mang `?task=<id>`; `app` chỉ import feature qua `index.ts`
- `frontend/src/features/tasks/{TasksPage.tsx,index.ts,api.ts,labels.ts}` -- `TaskForm` trong `Dialog` đã mở được theo id (`open`); `options[].done`
- `frontend/src/shared/ui` (`Dialog`, `Button`, `PageHeader`, `Card`, `ErrorBanner`, `Skeleton`), `shared/hooks/{useResource,useIsPhone}`
- `frontend/src/features/documentation/content.ts` (mục `lich`), `ux-system-thanghub/EXPERIENCE.md` dòng "Lịch"
- `frontend/src/architecture.test.ts`, `app/App.test.tsx` -- luật lớp và điều hướng

## Tasks & Acceptance

**Execution:**
- [x] `backend/.../calendar/{CalendarController,CalendarService}.java` + test mới -- `GET ?from&to`; đo 200 sự kiện (nhiều lặp) dưới 3 giây
- [x] `backend/.../task/{TaskController,TaskService}.java` + `TaskIntegrationTest` -- POST task nhận thân tùy chọn `title`, `due`, một giao dịch
- [x] `frontend/src/features/calendar/*` -- đường đi mỏng trước: lưới tháng (thứ Hai đầu tuần, trước/sau/"Hôm nay", đánh dấu hôm nay) với sự kiện và task; rồi "+N việc nữa", hộp ngày (danh sách, "Thêm sự kiện", "Thêm task"), hộp sự kiện, tóm tắt hôm nay và hộp danh sách, bản điện thoại, lỗi từng nguồn
- [x] `frontend/src/app/{App.tsx,routing.ts,calendarTasks.ts}`, `features/tasks/{TasksPage.tsx,index.ts}` -- nối nguồn task cho Lịch; mở `/tasks?task=<id>` bằng hộp sửa; Back về đúng tháng đang xem
- [x] `features/calendar/CalendarPage.test.tsx`, `features/tasks/TasksPage.test.tsx`, `app/App.test.tsx` -- mọi dòng ma trận phía giao diện, tiêu chí 1 đến 10, 500 task
- [x] `features/documentation/content.ts`, `ux-system-thanghub/EXPERIENCE.md` -- mô tả

**Acceptance Criteria:**
- Theo 11 tiêu chí của file story, mỗi tiêu chí có kiểm chứng tự động; bố cục (không cuộn ngang trên điện thoại, sáng và tối) xem trên trình duyệt.
- Given đang xem tháng khác, when bấm một task rồi bấm Back, then về trang Lịch ở tháng đó.

## Implementation Notes

Triển khai trực tiếp trong phiên, chỉ dùng subagent cho review. Backend 279 test xanh, frontend 189 xanh, `pnpm build` xanh. Chạy thử trên máy với dữ liệu mẫu, xem ảnh chụp nền sáng, nền tối và màn rộng 500px: lưới và danh sách ngày đúng, không thấy cuộn ngang. Chưa thử bấm tay trên điện thoại thật.

Thêm ngoài plan: trong một ngày, task đã xong xếp cuối để việc còn lại không bị đẩy vào "+N việc nữa"; `useResource` chỉ nhận câu trả lời mới nhất.

## Plan Change Log

## Review Triage Log

Lượt 1 (quick, một reviewer độc lập): high 0, medium 2, low 5, false 0, maybe-false 0. Không hoãn mục nào.

| Verdict | Route | Evidence |
|---|---|---|
| medium | patch | Lưu hay xóa xong muộn nạp lại tháng cũ đè lên tháng đang xem; `reload` giờ luôn tải khoảng đang cần, có test. Phần đóng nhầm hộp mở sau đó khi lưu chậm: reject, hiếm và cần thêm chốt. Phần "unlisted tính từ view cũ": sai, nó tính lúc vẽ |
| medium | patch | Ngày đang tải hay tải lỗi bị ghi "Chưa có việc nào."; chỉ ghi khi đã tải đủ khoảng đang xem, có test |
| low | patch | `reload` bị vượt trả về trước khi có dữ liệu, ảnh hưởng trang Sách; chờ lượt mới nhất, có test riêng |
| low | reject | Lưới tháng 1/2000 và 12/2200 xin ngày ngoài giới hạn năm; không gặp trong dùng thường, sửa cần thêm tham số |
| low | patch | Dòng trong danh sách trên điện thoại thấp hơn 44px; đặt `min-height` |
| low | patch | Danh sách quá hạn bỏ năm; hiện đủ ngày/tháng/năm |
| low | patch | Test đặt ngày còn lỏng và chưa đo chuyển tháng; kiểm theo ô, đo thêm |

## Design Notes

- Nối hai module ở `app/`: Lịch khai báo kiểu của nó (`{ list(): CalendarTask[]; create(title, date) }`, `CalendarTask = { id, title, date | null, time, due, done }`) và nhận qua props cùng `onOpenTask(id)`; `app/calendarTasks.ts` đổi dữ liệu của feature tasks sang dạng đó.
- Một hộp thoại tại một thời điểm: hộp ngày được thay bằng hộp thêm sự kiện, thêm task hay xem sự kiện. Hộp xem sự kiện chứa `EventRow` sẵn có.
- Máy tính: ô hiện tối đa 3 việc; bấm chỗ trống hoặc số ngày mở hộp ngày (nút số ngày cho bàn phím). Điện thoại: ô ghi số việc, bấm thì danh sách hiện dưới lưới.
- Task có dấu ☐ / ☑ trước tên (xong thì gạch ngang), sự kiện có giờ trước tên; tên đọc được ghi "Task" hay "Sự kiện".
- Tháng đang xem giữ trong `history.state` của mục Lịch.
- "Quá hạn", "đến hạn hôm nay" chỉ tính theo Due date (R10); lưới vẫn đặt task chỉ có Start date.

## Verification

**Commands:**
- `cd backend && mvn -q verify` -- expected: BUILD SUCCESS (cần Docker)
- `cd frontend && pnpm test && pnpm build` -- expected: xanh

**Manual checks (if no CLI):**
- Chạy thử trên máy, trình duyệt rộng và hẹp, sáng và tối: lưới giống bố cục Google Calendar, không cuộn ngang.

---
title: 'Chủ dự án đặt sự kiện lặp, sửa và xóa sự kiện'
type: feature
ticket: '2'
created: '2026-12-03'
status: built
baseline_revision: 'f71e636fc65378e0fafa63892e728b32b8df9dd7'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md'
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md'
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Sự kiện chỉ tạo được một lần; lịch học hằng tuần phải nhập lại, và sự kiện ghi sai thì không sửa, xóa được.

**Approach:** Thêm kiểu lặp (không lặp, hằng ngày, hằng tuần, hằng tháng), tính các lần xảy ra khi đọc, luôn giữ một nhắc chưa đến cho lần kế tiếp, và thêm sửa, xóa sự kiện (áp cho cả chuỗi).

## Boundaries & Constraints

**Always:** giờ Asia/Ho_Chi_Minh, lưu UTC; hằng tháng tính từ ngày bắt đầu, tháng ngắn lấy ngày cuối tháng; `calendar` chỉ phụ thuộc `core`; nhắc đã hiện giữ nguyên; xóa, hoặc sửa ngày, giờ, mức nhắc, kiểu lặp, thì bỏ cả nhắc đang hoãn, còn sửa chỉ tên, ghi chú thì giữ (quyết định của chủ dự án 2026-12-03); mọi API cần JWT, lỗi RFC 9457 kèm `field`; cập nhật mục "Lịch và nhắc việc" ở `/documentation`.

**Never:** chọn thứ trong tuần, ngày kết thúc lặp, sửa riêng một lần của chuỗi; email, thông báo trình duyệt, lưới tháng; lưu sẵn từng lần xảy ra vào bảng; đổi chuông của 4.1.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Lặp trong 30 ngày | hằng ngày/tuần/tháng | mỗi lần dưới đúng ngày; tuần giữ đúng thứ | `repeat` lạ: 400 `field=repeat` |
| Tháng ngắn | hằng tháng từ ngày 31 | tháng 30 ngày lấy ngày 30, tháng sau lại 31 | — |
| Bắt đầu trong quá khứ | chuỗi lặp | chỉ lần từ bây giờ; nhắc cho lần gần nhất còn kịp | — |
| Nhắc hiện | lần k hiện lần đầu | đúng một nhắc chờ cho lần kế còn kịp; hoãn rồi hiện lại không tạo thêm | — |
| App tắt nhiều ngày | nhắc lần k trễ | hiện một lần, bỏ qua các lần đã lỡ | — |
| Sửa giờ, mức nhắc, lặp | có nhắc chưa đến | nhắc cũ bỏ, nhắc mới đúng giờ; nhắc đã hiện giữ | dữ liệu sai: 400 `field`, không đổi |
| Xóa | xác nhận / hủy | sự kiện và nhắc chưa đến mất / không đổi | — |
| Không còn | sửa, xóa id đã xóa | giao diện báo và nạp lại | 404 |
| Chưa đăng nhập | PUT, DELETE | — | 401 |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/com/thanghub/calendar/{CalendarEvent,CalendarEventRepository,CalendarService,CalendarController}.java` -- hiện chỉ tạo và liệt kê; `create` kiểm dữ liệu và gọi `ReminderService.schedule` cùng giao dịch; nguồn `calendar.event`
- `backend/src/main/java/com/thanghub/core/reminder/{ReminderService,ReminderRepository}.java` -- `schedule` bỏ qua giờ đã qua; `cancel` bỏ nhắc chưa hiện và đóng nhắc đang hoãn; `deliverDue` khóa `SKIP LOCKED`
- `backend/src/main/resources/db/migration/` -- cao nhất là V10
- `backend/src/main/java/com/thanghub/book/BookController.java` -- mẫu PUT, DELETE, 404
- `backend/src/test/java/com/thanghub/calendar/CalendarReminderIntegrationTest.java` -- `MovableClock` (bắt đầu 08:00 10/12/2026), `Gate` channel, spy `ReminderService`
- `frontend/src/{CalendarPage.tsx,calendarApi.ts}` -- `EventForm` chỉ tạo; thông báo sau lưu (`past`, `noReminder`)
- `frontend/src/BooksPage.tsx` -- mẫu nút Sửa, Xóa, xác nhận trong dòng, 404 thì nạp lại
- `frontend/src/{styles.css,docs-content.ts}`, `CalendarPage.test.tsx`

## Tasks & Acceptance

**Execution:**
- [x] `db/migration/V11__cal_event_repeat.sql` -- cột `repeat_kind` mặc định `none`, có check
- [x] `calendar/Recurrence.java` -- tính lần xảy ra thứ n từ ngày bắt đầu, lần đầu từ một mốc
- [x] `core/reminder/{ReminderFirstDelivered,ReminderService}.java` -- phát sự kiện Spring khi nhắc hiện lần đầu; thêm cách chỉ bỏ nhắc chưa từng hiện
- [x] `calendar/*` -- `repeat`, danh sách theo lần xảy ra, `PUT`/`DELETE /api/v1/calendar/events/{id}`, nghe sự kiện để lên nhắc lần kế
- [x] `frontend/src/{calendarApi.ts,CalendarPage.tsx,styles.css}` -- chọn kiểu lặp, Sửa, Xóa có xác nhận, xử lý 404
- [x] `frontend/src/docs-content.ts` -- cập nhật mục Lịch
- [x] Test backend (ma trận, quét đua với xóa) và `CalendarPage.test.tsx`

**Acceptance Criteria:**
- Theo 11 tiêu chí của story 4.2, mỗi tiêu chí có test tự động.
- Given sự kiện lặp, when sửa, then hộp thoại hiện ngày bắt đầu của chuỗi và thay đổi áp cho mọi lần.
- Given 200 sự kiện nhiều sự kiện lặp, when mở danh sách, then hiện dưới 3 giây.

## Implementation Notes

Triển khai trực tiếp (không dùng subagent). Sau review: `mvn clean verify` 176 test xanh; `pnpm test` 109 test xanh; `pnpm build` xanh. Chưa xem trên trình duyệt thật.

Khác plan: thay vì "chỉ bỏ nhắc chưa từng hiện", core thêm `ReminderService.retitle` đổi tên nhắc đang chờ và giữ giờ. Bỏ rồi lên lại sẽ làm mất nhắc vừa đến hạn mà job chưa quét khi chỉ sửa tên. Khi chỉ sửa tên, ghi chú mà không còn nhắc chờ thì lên lại.

Lần xảy ra tính ở `calendar/Recurrence.java`; quy tắc tháng ngắn kiểm ở `RecurrenceTest` vì đồng hồ giả đẩy xa vài tháng làm phiên đăng nhập trong test hết hạn.

## Plan Change Log

## Review Triage Log

Lượt 1 (quick, một reviewer độc lập): medium 2, low 4, false 0, maybe-false 0.

| Verdict | Route | Evidence |
|---|---|---|
| low | patch | Xác nhận xóa bấm hai lần gửi hai DELETE, lần hai 404 báo nhầm "không còn"; đã khóa nút khi đang gửi |
| low | patch | Lỗi xóa cũ không được xóa khi hủy hoặc thử lại; đã xóa |
| medium | patch | Sửa chỉ tên của sự kiện một lần báo nhầm "sẽ không có nhắc" dù nhắc được giữ; chỉ cảnh báo khi giờ, mức nhắc, lặp đổi |
| low | patch | Gợi ý ở form và /documentation sai với sự kiện lặp; đã sửa lời |
| low | reject | Chuỗi hằng tháng cách 31 ngày có khoảng một ngày không nằm trong danh sách 30 ngày nên không bấm sửa, xóa được; hiếm, sửa cần thêm màn hoặc đổi khung xem do intent định |
| medium | patch | Tiêu chí 6 thiếu test sửa ngày và ghi chú; đã thêm `keepsAChangedDateAndNote` |

## Design Notes

Lần thứ n luôn tính từ ngày bắt đầu (`start.plusMonths(n)`), không cộng dồn, nên ngày 31 không trôi thành 30. Nhảy tới gần mốc bằng khoảng cách ngày/tuần/tháng thay vì lặp từ đầu.

Nhắc lần kế: lần đầu tiên sau `eventAt` vừa hiện mà giờ nhắc chưa qua. Listener chạy trong giao dịch quét và khóa dòng sự kiện bằng `FOR UPDATE SKIP LOCKED`; sửa, xóa khóa dòng sự kiện trước rồi mới đụng nhắc và luôn lên lại nhắc chưa đến. Nhờ vậy quét đua với xóa không để lại nhắc mồ côi và không deadlock.

## Verification

**Commands:**
- `cd backend && mvn -q verify` -- expected: BUILD SUCCESS (cần Docker)
- `cd frontend && pnpm test && pnpm build` -- expected: xanh

**Manual checks (if no CLI):**
- Trên trình duyệt: tạo sự kiện hằng tuần, sửa, xóa; xem trang Lịch trên máy tính và điện thoại.

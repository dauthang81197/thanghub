---
title: 'Chủ dự án tạo sự kiện và thấy nhắc đúng giờ trong app'
type: feature
ticket: '1'
created: '2026-12-03'
status: built
baseline_revision: 'eaa946cf7b2fa8219765ba9b7dfea1988f6091a7'
route: full
route_source: auto
risk: medium
review: quick
review_source: auto
lenses_ran: [quick-inline]
review_loop_iteration: 0
context:
  - _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md
  - _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md
  - _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Chủ dự án chưa đặt được sự kiện (lịch học) và app không nhắc gì.

**Approach:** Thêm nhắc việc dùng chung ở `core` (bảng, `ReminderService`, kênh trong app, job quét), module `calendar` cho sự kiện một lần, trang Lịch (danh sách 30 ngày tới) và chuông nhắc với Đã xem, Hoãn 10 phút.

## Boundaries & Constraints

**Always:** giờ nhập và hiện theo Asia/Ho_Chi_Minh, lưu UTC; UUID v7; bảng `core_reminder`, `cal_event`; `calendar` chỉ phụ thuộc `core`, module khác tạo và hủy nhắc qua `ReminderService` theo (loại nguồn, id nguồn); quét chạy hai lần hay hai bản cùng lúc vẫn chỉ hiện một nhắc (`FOR UPDATE SKIP LOCKED`); mỗi nhắc giữ giờ đáng nhắc và giờ hiện lần đầu; mọi API cần JWT, lỗi RFC 9457 kèm `field`.

**Never:** lặp, sửa, xóa sự kiện (4.2); email, thông báo trình duyệt, WebSocket, Kafka, Redis; lưới tháng; đổi code chi tiêu và sách.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Tạo sự kiện | tên, `date`, `time`, ghi chú tùy chọn, `lead` ∈ 0/10/30/60/1440 phút | 201, hiện trong danh sách sắp tới | — |
| Dữ liệu sai | tên trống hoặc > 300, ngày/giờ sai, lead lạ, ghi chú > 5000 | không lưu | 400 `field` |
| Danh sách | sự kiện đã qua, trong 30 ngày, sau 30 ngày | chỉ trong 30 ngày, gần nhất trước | — |
| Đến hạn | 10:00, lead 10, đồng hồ 09:49 rồi 09:50 | trước hạn không có; từ hạn có đúng một nhắc | — |
| Quét lặp | quét hai lần, hai luồng | một nhắc | — |
| Đã xem | nhắc đang hiện | rời danh sách | id không còn hiện: 404 |
| Hoãn | nhắc đang hiện | biến mất, hiện lại sau 10 phút; giờ hiện lần đầu giữ nguyên | 404 như trên |
| Trễ | app tắt lúc đến hạn | lần quét kế vẫn hiện, đo được là trễ | — |
| Giờ nhắc đã qua lúc tạo | sự kiện sau 5 phút, lead 60 | lưu sự kiện, không tạo nhắc | — |
| Hủy theo nguồn | `cancel(loại, id)` | nhắc chưa từng hiện bị bỏ, đã hiện giữ | — |
| Chưa đăng nhập | không token | — | 401 |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/com/thanghub/book/*` -- mẫu entity/service/controller; `core/web/ApiProblem`, `core/common/UuidV7`, bean `Clock` ở `core/SecurityConfig`
- `backend/src/main/java/com/thanghub/Application.java` -- chưa bật scheduling
- `backend/src/main/resources/db/migration/` -- V9, V10
- `backend/src/test/java/com/thanghub/expense/BudgetForecastIntegrationTest.java` -- mẫu `MovableClock` + đăng nhập giả
- `backend/src/test/java/com/thanghub/ArchitectureTest.java` -- luật `calendar`, `core` đã có
- `frontend/src/App.tsx` -- bộ định tuyến nhỏ, thanh bên ("Lịch" đang "Sắp có"), tabbar, màn unreachable (giữ nguyên)
- `frontend/src/{bookApi.ts,BooksPage.tsx,Dialog.tsx,styles.css,docs-content.ts}` -- mẫu API, trang, hộp thoại

## Tasks & Acceptance

**Execution:**
- [x] `db/migration/V9__core_reminder.sql`, `V10__cal_event.sql` -- hai bảng
- [x] `core/reminder/{Reminder,ReminderRepository,ReminderService,NotificationChannel,InAppChannel,ReminderJob,ReminderController}.java` -- đặt, hủy, quét, `GET /api/v1/reminders`, `POST /{id}/seen`, `POST /{id}/snooze`
- [x] `calendar/{CalendarEvent,CalendarEventRepository,CalendarService,CalendarController}.java` -- `GET/POST /api/v1/calendar/events`, đặt nhắc trong cùng giao dịch
- [x] `frontend/src/{calendarApi.ts,CalendarPage.tsx,ReminderBell.tsx,App.tsx,styles.css}` -- trang `/calendar`, nav và tabbar, chuông
- [x] `frontend/src/docs-content.ts` -- mục "Lịch và nhắc việc"
- [x] Test backend `ReminderIntegrationTest`, `CalendarIntegrationTest`; frontend `CalendarPage.test.tsx`, `ReminderBell.test.tsx`, nav trong `App.test.tsx`

**Acceptance Criteria:**
- Theo 14 tiêu chí của story 4.1, mỗi tiêu chí có test tự động.
- Given app chạy thật, when đặt một nhắc đến hạn sau vài phút, then chuông hiện trong ±1 phút (check ngoài tiêu chí).

## Implementation Notes

Triển khai trực tiếp (không dùng subagent). Chạy thật: `mvn verify` 148 test xanh (thêm 13 test ở `CalendarReminderIntegrationTest`, gộp cả nhắc và lịch thay cho hai lớp như plan); `pnpm test` 91 test xanh ba lần liên tiếp và `pnpm build` xanh, **trên cây làm việc có cả thay đổi chưa commit của một phiên khác** (`Dialog.tsx`, `ExpensePage.tsx`, `GoalsPanel.tsx`, `BudgetPanel.tsx`, `AmountDialog.tsx`, `AmountPreview.tsx`, `Dialog.test.tsx`, `DESIGN.md`, một phần `styles.css` và `docs-content.ts`). Phiên kia sau đó commit phần của nó (`0e4f61b`); chạy lại trên `0e4f61b` cộng phần của story này trước khi commit: 148 test backend, 91 test frontend xanh, build xanh.

Thêm ngoài plan: `backend/pom.xml` tắt job quét trong test (context Spring được giữ lại sau khi container DB dừng, job quét giữ JVM treo 30 giây lúc thoát). Trang Lịch báo "đã lưu" khi sự kiện nằm ngoài khung 30 ngày.

Check ngoài tiêu chí: test tạm (đã xóa) để job quét thật chạy với đồng hồ thật trên PostgreSQL 16: nhắc hiện trễ 9,8 giây so với giờ hẹn. Chưa chạy app thật trên trình duyệt với đăng nhập Google, chưa xem giao diện bằng mắt (chuông, thanh tab điện thoại 6 mục).

## Plan Change Log

## Review Triage Log

Review `quick` do người build tự rà trong phiên (không có subagent độc lập).

| Verdict | Route | Evidence |
|---|---|---|
| medium | patch | Job quét chạy trong các context test đã đóng DB làm JVM bị kill khi thoát; đã tắt trong cấu hình surefire, chạy lại không còn |
| low | accept | Một kênh gửi ném lỗi sẽ rollback cả đợt quét; hiện chỉ có kênh trong app không làm gì, xét lại khi thêm email |
| low | accept | Chỉ nhắc khi app đang mở; đúng phạm vi (không thông báo trình duyệt, không email) |

## Design Notes

Độ trễ: server quét mỗi 15 giây (dày hơn mức "mỗi phút" của C2), giao diện hỏi mỗi 20 giây và khi tab được mở lại; xấu nhất khoảng 35 giây, nằm trong ±1 phút. Nhắc có `due_at` (không đổi), `next_at` (đổi khi hoãn), `delivered_at` (null khi chờ), `first_delivered_at` (đo OKR-3), `seen_at`. Quét: khóa các dòng chờ có `next_at <= now`, gọi mọi `NotificationChannel`, ghi `delivered_at` trong một giao dịch.

## Verification

**Commands:**
- `cd backend && mvn -q verify` -- expected: BUILD SUCCESS (cần Docker)
- `cd frontend && pnpm test && pnpm build` -- expected: xanh

**Manual checks (if no CLI):**
- Chạy backend và frontend, đăng nhập, tạo sự kiện sau 2 phút nhắc đúng giờ, xem chuông.

---
title: 'Chủ dự án xem lịch theo tuần và ngày'
type: feature
ticket: '7'
created: '2026-12-04'
status: built
baseline_revision: '90042ff7a13dc25fac1f14a304dc3c5d6db37115'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/initiative-thanghub/tickets/epic-task-kieu-notion/tickets/story-chu-du-an-xem-lich-theo-tuan-va-ngay.md'
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md'
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Trang Lịch chỉ có lưới tháng, không thấy được việc trong tuần hay ngày xếp theo giờ.

**Approach:** Thêm kiểu xem Tuần và Ngày chia theo khung giờ, cùng sự kiện, task và thao tác như lưới tháng, theo 10 tiêu chí của story 5.7 (file story trong `context` là hợp đồng nghiệm thu).

## Boundaries & Constraints

**Always:** ngày giờ theo Asia/Ho_Chi_Minh; lưới tháng, tóm tắt hôm nay, sửa xóa sự kiện giữ như hiện nay; ngày chưa tải không bị coi là trống; frontend feature không import feature khác; chỉ `shared/` import MUI; mục chạm trên điện thoại tối thiểu 44px; không dùng đỏ ngoài chi và xóa; cập nhật `/documentation` và EXPERIENCE.md.

**Never:** thời lượng hay giờ kết thúc của sự kiện; kéo thả, kéo giãn; nhắc hạn task (5.4); đổi API, dữ liệu hay cách tính lần lặp; thêm thư viện lịch.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Đổi kiểu, đi trước sau | Tháng, Tuần, Ngày; nút và phím ← → | giữ ngày chọn; bước một tháng, tuần, ngày, kể cả qua năm; "Hôm nay" về hôm nay | — |
| Nhớ kiểu | lần đầu; đã chọn; giá trị lưu hỏng hay không đọc được | Tháng; kiểu đã chọn; Tháng | không lỗi |
| Xếp ô | có giờ, không giờ, 00:00, 23:59, nhiều việc cùng giờ | đúng hàng giờ, hàng "Cả ngày"; mọi việc đều hiện, không đè nhau | — |
| Bấm việc | sự kiện; task rồi Back | hộp sự kiện; trang Task, Back về đúng kiểu và ngày | — |
| Bấm chỗ trống | khung giờ; ô "Cả ngày" | chọn sự kiện hoặc task; điền ngày và giờ tròn; "Cả ngày" chỉ ngày | tạo lỗi thì giữ hộp, báo |
| Giờ mở đầu | không việc trước 07:00; có việc 05:00 | cuộn tới 07:00; tới 05:00; nạp lại không kéo người dùng đi | — |
| Điện thoại, Tuần | bấm ngày trong hàng 7 ngày | khung giờ của riêng ngày đó | — |
| Chưa tải xong, lỗi | đang tải; sự kiện hay task lỗi | ghi "Đang tải…" hoặc "Chưa tải được đủ việc.", bên còn lại vẫn hiện | băng lỗi có "Thử lại" |

</frozen-after-approval>

## Code Map

- `frontend/src/features/calendar/CalendarPage.tsx` -- `view = {month, day}` giữ trong `history.state.calendar` (`remembered`); `month` resource khóa theo `from`; `turn`, thanh `month-bar`, `Open` (một hộp), `afterSave`/`unlisted` theo `from`,`to`
- `.../calendar/month.ts` -- `weeksOf`, `byDay` (đã xếp không giờ trước, xong sau), `spokenDay`, `plusDays` (chưa export)
- `.../calendar/components/{ItemButton,ItemList,MonthGrid,NewTaskForm,EventForm}.tsx` -- dùng lại; `EventForm` nhận `date`, thêm `time`; `NewTaskForm` ghi hạn
- `.../calendar/tasks.ts`, `app/calendarTasks.ts`, `features/tasks/dated.ts` -- `create(title, date)` thêm `time`; API POST task đã nhận `due.time`
- `shared/ui/form/SegmentedControl.tsx` -- nút chọn kiểu xem
- `app/App.tsx` -- trang được dựng lại khi trợ lý chat đổi dữ liệu (`key={version}`): kiểu và ngày phải sống qua đó nhờ `history.state`
- `features/calendar/CalendarPage.test.tsx`, `app/App.test.tsx` -- mẫu test, "hôm nay" giả là 10/12/2026
- `features/documentation/content.ts` mục `lich` ("Chưa có kiểu xem Tuần và Ngày" hết đúng), `EXPERIENCE.md` dòng "Lịch"

## Tasks & Acceptance

**Execution:**
- [x] `features/calendar/{CalendarPage.tsx,month.ts,calendar.css}`, `components/TimeGrid.tsx` -- đường đi mỏng trước: chọn kiểu xem, khoảng tải theo kiểu, lưới giờ cho Tuần và Ngày
- [x] `features/calendar/*`, `app/calendarTasks.ts`, `features/tasks/dated.ts` -- nhớ kiểu trên máy; bấm khung giờ tạo sự kiện hoặc task có giờ; cuộn tới giờ mở đầu; `components/WeekStrip.tsx` cho điện thoại; trạng thái tải
- [x] `features/calendar/CalendarPage.test.tsx`, `app/App.test.tsx` -- mọi dòng ma trận, tiêu chí 1 đến 9, đo 500 task và 200 sự kiện
- [x] `features/documentation/content.ts`, `ux-system-thanghub/EXPERIENCE.md` -- mô tả

**Acceptance Criteria:**
- Theo 10 tiêu chí của file story, mỗi tiêu chí có kiểm chứng tự động; bố cục (không cuộn ngang trên điện thoại, sáng và tối) xem bằng ảnh chụp bản chạy thử.

## Implementation Notes

Triển khai trực tiếp trong phiên, chỉ dùng subagent cho review. Chỉ sửa frontend. Frontend 205 test xanh, `pnpm build` xanh; backend không đổi, `mvn -q clean verify` xanh (271 test). Chạy thử trên máy với dữ liệu mẫu, xem ảnh chụp kiểu Tuần (rộng, nền sáng), Ngày (nền tối) và Tuần trên màn 500px. Chưa bấm tay trên điện thoại thật.

Khác plan: hàng "Cả ngày" cao có hạn và tự cuộn trong ô khi nhiều việc (kèm số "N việc"), để không đẩy các giờ ra khỏi màn. Test điều hướng Back nằm ở test của Lịch (qua `history.state`), `App.test.tsx` chỉ thêm kiểm mục tài liệu.

## Plan Change Log

## Review Triage Log

Lượt 1 (quick, một reviewer độc lập): high 0, medium 0, low 7, false 0, maybe-false 0. Không hoãn mục nào.

| Verdict | Route | Evidence |
|---|---|---|
| low | patch | Cuộn mở đầu chốt trước khi dữ liệu đến khi một bên lỗi; theo dữ liệu tới khi đủ rồi mới chốt, có test |
| low | patch | Lưu chuỗi lặp không có lần nào trong ngày, tuần đang xem mà không báo; hỏi theo dữ liệu đã tải, có test |
| low | patch | Nút chọn kiểu xem thấp hơn 44px trên điện thoại; đặt `min-height` |
| low | patch | Hàng "Cả ngày" nhiều việc đẩy mất chỗ bấm tạo; nút tạo nằm ngoài vùng cuộn, ghi số việc, có test. Việc quá số hiện được phải cuộn trong ô |
| low | patch | Hàng 7 ngày trên điện thoại đánh dấu hôm nay chỉ bằng màu chữ; thêm vòng tròn đặc |
| low | patch | `/documentation` thiếu thao tác và một câu cũ; sửa |
| low | patch | Thiếu test lỗi tạo từ khung giờ, test mục tài liệu; thêm |

## Design Notes

- Một `TimeGrid` nhận danh sách ngày: 7 ngày (Tuần), 1 ngày (Ngày, và Tuần trên điện thoại). Là bảng: hàng "Cả ngày" rồi 24 hàng giờ; việc trong một ô xếp chồng dọc, hàng tự cao lên, nên không bao giờ đè nhau. Không định vị tuyệt đối theo phút.
- Mỗi ô có một nút tạo chiếm phần trống (bàn phím dùng được); bấm mở hộp chọn "Thêm sự kiện" / "Thêm task".
- Kiểu xem: `history.state` trước (cho Back), rồi `localStorage` (`thanghub.calendar.mode`), rồi Tháng.
- Bấm một ngày ở lưới tháng cũng đặt ngày chọn, để chuyển sang Tuần hay Ngày thấy đúng ngày đó.

## Verification

**Commands:**
- `cd frontend && pnpm test && pnpm build` -- expected: xanh
- `cd backend && mvn -q verify` -- expected: BUILD SUCCESS (cần Docker; backend không đổi)

**Manual checks (if no CLI):**
- Chạy thử trên máy, ảnh chụp rộng và hẹp, sáng và tối: lưới giờ đúng, không cuộn ngang.

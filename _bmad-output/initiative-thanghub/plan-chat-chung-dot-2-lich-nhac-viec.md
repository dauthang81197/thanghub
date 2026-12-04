---
title: 'Chat chung đợt 2: lịch và nhắc việc qua chat'
type: feature
ticket: ''
created: '2026-12-04'
status: built
baseline_revision: '1162a8d621c92f42022f794a7210aec7f527e7ca'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md'
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md'
  - '{project-root}/docs/decisions/adr-chat-chung-cong-cu-va-xac-nhan.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Trợ lý chat mới làm được phần chi tiêu; lên lịch, xem lịch và xử lý nhắc vẫn phải bấm tay.

**Approach:** Module lịch và phần nhắc việc dùng chung khai báo công cụ cho chat, theo nền đợt 1: xem trả lời ngay, mọi thay đổi chờ Xác nhận. Thành công: "thứ 6 này 9h họp nhóm, nhắc trước 30 phút" ra thẻ đúng ngày giờ, xác nhận xong thấy trên lịch và chuông nhắc đúng giờ.

## Boundaries & Constraints

**Decisions (chủ dự án, 2026-12-04):** Trước khi có đợt task: câu có chữ "nhắc" và giờ thì tạo sự kiện lịch có nhắc; câu việc phải làm không xin nhắc thì nói task chưa hỗ trợ và hỏi có muốn đặt vào lịch không. Cuộc hẹn rõ ràng thì vào lịch.

**Always:** Giữ nguyên các bảo đảm đợt 1 (model không tự ghi; xác nhận một lần, một giao dịch; đích đã đổi thì không ghi; kể cả đánh dấu đã xem và hoãn nhắc). Ngày giờ là giờ Việt Nam; thiếu giờ thì hỏi, không đoán. Quy tắc ghi chỉ nằm ở service. Sửa hay xóa sự kiện lặp áp cho cả chuỗi và thẻ nói rõ. Giờ nhắc đã qua thì thẻ báo sẽ không nhắc.

**Never:** công cụ cho task (đợt 3), sách (đợt 4); loại nhắc mới ngoài sự kiện; sửa riêng một buổi trong chuỗi; kiểu lặp hay mức nhắc mới; email; đổi cách gửi nhắc.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Thêm | "mai 9h họp, nhắc trước 30 phút, lặp hằng tuần" | Thẻ có tên, ngày, giờ, nhắc, lặp | Thiếu giờ: hỏi lại |
| Giờ đã qua | sự kiện một lần trong quá khứ | Thẻ ghi "sẽ không nhắc" | |
| Việc phải làm | "mai nộp báo cáo" | Nói task chưa hỗ trợ, hỏi có đặt vào lịch không | Không tạo thẻ |
| Mức nhắc lạ | "nhắc trước 2 tiếng" | Nói các mức có: 0, 10, 30, 60 phút, 1 ngày | Không tạo thẻ |
| Sửa, xóa | "dời họp mai sang 10h" | Thẻ có giá trị cũ và mới | Nhiều sự kiện khớp: hỏi lại |
| Chuỗi | xóa sự kiện lặp | Thẻ ghi "cả chuỗi" | Xin xóa một buổi: nói chưa hỗ trợ |
| Xem lịch | "tuần sau có gì", "sinh nhật mẹ ngày nào" | Trả lời ngay, khớp trang Lịch | Khoảng quá 62 ngày: chia nhỏ hoặc tìm theo tên |
| Nhắc đang hiện | "hoãn nhắc uống thuốc", "đã xem hết nhắc" | Thẻ, xác nhận mới đổi trên chuông | Nhắc không còn hiện: thẻ báo, không ghi |
| Đích đã đổi | sự kiện bị sửa sau khi xem trước | Không ghi | Thẻ báo đã đổi |

</frozen-after-approval>

## Code Map

- `core/assistant/` -- `AssistantModule` (tools, context, queryViews), `AssistantTool.Read/Write`, `Preview`, `ToolInput`; `ChatService.INSTRUCTIONS` đang chứa luật riêng của chi tiêu và câu "chỉ làm được phần chi tiêu"; `system()` chỉ đưa ngày, chưa có giờ.
- `expense/ExpenseAssistant.java` -- mẫu cho module; chỉ chuyển luật chi tiêu vào `context()`.
- `calendar/CalendarService.java` -- `create/update/delete(Draft)` (mọi trường là chữ; lead 0|10|30|60|1440; repeat none|daily|weekly|monthly), `upcoming()`, `between()` tối đa 62 ngày; tự lo nhắc. Chưa có tìm theo tên.
- `core/reminder/ReminderService.java` -- `showing()`, `markSeen`, `snooze` (10 phút). Nhắc chỉ do module khác tạo (AD-5).
- `db/migration/` -- mới nhất V17; role đọc được cấp quyền mọi view schema `ai` lúc khởi động.
- `frontend/src/app/App.tsx` -- `version` mới chỉ tới `ExpensePage`; `features/calendar/CalendarPage.tsx` (`range`, `now`, `tasks` là `useResource`), `features/reminders/useReminders.ts` (`reload`).
- `core/assistant/ChatIntegrationTest.java`, `FakeClaude.java` -- cách test.

## Tasks & Acceptance

**Execution:**
- [x] `core/assistant/ChatService.java`, `expense/ExpenseAssistant.java` -- lời dặn chung chỉ còn luật chung và phạm vi làm được; luật chi tiêu về module; thêm giờ hiện tại
- [x] `calendar/CalendarAssistant.java` (+ truy vấn tìm theo tên) -- trước tiên `add_event` thông tới trang Lịch; rồi xem theo khoảng ngày, tìm, sửa, xóa
- [x] `core/reminder/ReminderAssistant.java` -- xem nhắc đang hiện; đề xuất đã xem, hoãn
- [x] `db/migration/V18__calendar_ai_views.sql` -- `ai.calendar_events` (có giờ Việt Nam), `ai.reminders`
- [x] `frontend/src/app/App.tsx`, `features/calendar/`, `features/reminders/` -- nạp lại lịch và chuông sau xác nhận, giữ chế độ và ngày đang xem
- [x] `features/assistant/components/ChatPanel.tsx` -- lời giới thiệu có lịch, nhắc
- [x] test backend theo ma trận (model giả) và test frontend nạp lại
- [x] ADR chat (dữ liệu lịch cũng gửi Anthropic), arch-spine nếu cần, `documentation/content.ts`

**Acceptance Criteria:**
- Given đang xem tuần khác ở trang Lịch, when xác nhận thêm sự kiện trong tuần đó, then sự kiện hiện ra và tuần đang xem giữ nguyên.
- Given sự kiện tạo qua chat, when tới giờ nhắc, then chuông hiện như sự kiện tạo bằng tay.
- Given câu hỏi chi tiêu, when gửi sau đợt này, then hành vi đợt 1 không đổi.

## Implementation Notes

- Làm trong worktree `../thanghub-chat` (nhánh `feat/chat-lich`) vì phiên khác đang sửa module task. Làm trực tiếp, không dùng subagent viết code.
- Phiên đó đã commit `V18__task_column.sql` trước, nên migration của đợt này đổi thành `V19__calendar_ai_views.sql`.
- Hook `shared/hooks/useOnBump.ts` gom việc nạp lại sau xác nhận cho trang Chi tiêu, Lịch và chuông.
- Arch-spine không đổi: không thêm quyết định kiến trúc mới ngoài ADR chat.

## Plan Change Log

## Review Triage Log

| # | Phát hiện | Mức | Xử lý | Bằng chứng |
|---|-----------|-----|-------|------------|
| 1 | Lời dặn "thiếu ngày thì hỏi" đổi hành vi ghi chi tiêu | medium | patch | `add_entry.date` là tùy chọn; sửa câu dặn theo tham số bắt buộc |
| 2 | View nhắc trả giờ không theo giờ Việt Nam | medium | patch | View chỉ còn cột `*_vietnam`; có test |
| 3 | Tìm sự kiện giữ 50 kết quả cũ nhất | medium | patch | Sắp tới xếp trước; có test |
| 4 | Danh sách bị cắt ở 50 buổi mà không báo | medium | patch | Nâng 200 và trả `truncated` |
| 5 | Chỉ có một đầu khoảng ngày thì trả một ngày | low | patch | Lấy 30 ngày từ hoặc đến; mô tả công cụ nói rõ |
| 6 | Thông báo "Đã lưu" cũ còn sau thay đổi qua chat | low | patch | Xóa thông báo khi nạp lại |
| 7 | Cảnh báo "sẽ không nhắc" chỉ tính lúc tạo thẻ | medium | patch | Cảnh báo vào ảnh chụp đích; thẻ cũ thành lỗi thời; có test |
| 8 | Xem trước giữ khóa dòng rồi rollback có thể làm chuỗi mất lời nhắc kế tiếp | high | patch (lớn hơn mức tầm thường: thêm `holdDelivery`, làm thẳng thay vì dựng lại) | `planNext` bỏ qua dòng bị khóa; nay lượt quét chờ bên đang giữ sự kiện (khóa advisory, các lượt quét vẫn song song); `CalendarHoldTest` |

## Design Notes

Không thêm bảng hay loại nhắc: nhắc việc là sự kiện lịch với mức nhắc, nên chuông, hoãn và chuỗi dùng lại nguyên. Ảnh chụp đích của sự kiện gồm tên, giờ, ghi chú, mức nhắc, kiểu lặp; của nhắc gồm tên và trạng thái đang hiện. Sửa chỉ gửi trường cần đổi, công cụ ghép với giá trị hiện tại rồi gọi `update`; ghi chú và các lựa chọn cần cách "bỏ" rõ ràng (`none`), vì chữ rỗng nghĩa là giữ nguyên.

## Verification

**Commands:**
- `cd backend && mvn verify` -- expected: pass, gồm ArchUnit
- `cd frontend && pnpm test && pnpm build` -- expected: pass

**Manual checks (if no CLI):**
- Với key thật: thêm sự kiện nhắc sau vài phút qua chat, thấy chuông; hoãn rồi xóa qua chat.

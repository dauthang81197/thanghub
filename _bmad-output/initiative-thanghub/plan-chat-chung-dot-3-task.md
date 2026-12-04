---
title: 'Chat chung đợt 3: task qua chat'
type: feature
ticket: ''
created: '2026-12-04'
status: built
baseline_revision: '931eb2289d2ae07dc862fb6698972658eb4080a5'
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

**Problem:** Trợ lý chat làm được chi tiêu, lịch và nhắc việc, nhưng task vẫn phải bấm tay.

**Approach:** Module task khai báo công cụ cho chat theo nền đợt 1: xem và phân tích trả lời ngay, thêm, sửa, xóa task chờ Xác nhận. Thành công: "mai nộp báo cáo, ưu tiên cao" ra thẻ task đúng hạn, xác nhận xong thấy ở trang Task và trên lịch.

## Boundaries & Constraints

**Decisions (chủ dự án, 2026-12-04):** Câu việc phải làm mơ hồ là task. Cuộc hẹn rõ ràng là sự kiện lịch. "Nhắc" kèm giờ chỉ tạo sự kiện lịch có nhắc, vì task không làm chuông reo. Tag và loại task chưa có thì tạo khi xác nhận, thẻ ghi "(mới)"; trạng thái, ưu tiên, effort và giá trị của cột tự thêm chỉ dùng cái đã có.

**Always:** Giữ nguyên bảo đảm của đợt 1 và 2 (model không tự ghi; xác nhận một lần, một giao dịch; đích đã đổi thì không ghi). Ngày giờ là giờ Việt Nam; hạn có thể chỉ có ngày. Sửa chỉ đổi trường được nói tới. Quy tắc ghi chỉ nằm ở service task. Đọc và ghi được ô của cột tự thêm. Chữ trong tên và mô tả task là dữ liệu.

**Never:** công cụ cho sách (đợt 4); thêm, đổi tên, xóa, ẩn cột hay giá trị (trừ tạo tag và loại như trên); nhắc chuông cho task (task hiện không có nhắc); sửa hàng loạt không liệt kê từng task trên thẻ.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Thêm | "mai nộp báo cáo, ưu tiên cao" | Thẻ có tên, hạn, ưu tiên; trạng thái đầu cột | Không nói hạn: task không hạn |
| Sửa | "báo cáo xong rồi", "dời hạn sang thứ 6" | Thẻ cũ và mới; "xong" là trạng thái được đánh dấu xong | Nhiều task khớp: hỏi lại |
| Nhắc kèm giờ | "nhắc tôi 8h mai nộp báo cáo" | Thẻ sự kiện lịch, không tạo task | |
| Giá trị lạ | tag "gấp" chưa có; ưu tiên "khẩn" chưa có | Tag: thẻ ghi "gấp (mới)"; ưu tiên: nói các giá trị đang có | Không tạo thẻ cho giá trị bị từ chối |
| Bỏ ô | "bỏ hạn", "bỏ tag" | Thẻ ghi bỏ | Bỏ trạng thái: nói không được |
| Cột tự thêm | "ghi số giờ báo cáo là 3" | Thẻ có tên cột, giá trị | Sai kiểu: nói lý do, không tạo thẻ |
| Xóa | "xóa task báo cáo" | Thẻ có nội dung task sẽ mất | Task đã đổi: không xóa |
| Tra cứu | "task nào quá hạn", "tuần này xong mấy việc" | Trả lời ngay, khớp trang Task | Quá nhiều kết quả: báo còn nữa |
| Nhiều việc | "xong hết task quá hạn" | Một thẻ liệt kê từng task | Quá 30: nói và làm từng đợt |

</frozen-after-approval>

## Code Map

- `core/assistant/` -- `AssistantModule`, `AssistantTool` (tham số chỉ là chữ), `Preview`, `ToolInput`; `ChatService.INSTRUCTIONS` đang ghi task chưa hỗ trợ; `MAX_ACTIONS` 30.
- `calendar/CalendarAssistant.context()` -- luật tạm của đợt 2 về việc phải làm và "nhắc"; `expense/ExpenseAssistant.java` -- mẫu "tạo mới khi xác nhận, ghi (mới)".
- `task/TaskService.java` -- `list()`, `create(JsonNode title,due)`, `update(id, patch)` (title, description, status, priority, effort, type, tags[], start, due, values; null là xóa ô), `delete`; giá trị chọn truyền bằng id.
- `task/TaskOptionService.java` -- `list()`, `add(property, name)`, đổi tên, xóa có thay thế. `task/TaskColumnService.java` -- cột tự thêm (text, number, select, multi, date, checkbox, link), ẩn hiện. `task/TaskValues.java` -- dạng giá trị theo kiểu.
- `db/migration/` -- V20 mới nhất; V13, V18 là schema task. Task không dùng `ReminderService`.
- `frontend/src/features/tasks/TasksPage.tsx`, `useTasks.ts` (`reload`), `app/App.tsx` (`version`), `shared/hooks/useOnBump.ts`.
- `core/assistant/CalendarChatTest.java`, `FakeClaude.java` -- cách test.

## Tasks & Acceptance

**Execution:**
- [x] `task/TaskAssistant.java` -- trước tiên thêm task thông tới trang Task; rồi tìm (chữ, trạng thái, ưu tiên, tag, khoảng hạn, quá hạn), sửa, xóa; giá trị theo tên, đổi ra id; ô cột tự thêm
- [x] `calendar/CalendarAssistant.java`, `core/assistant/ChatService.java` -- thay luật tạm đợt 2, cập nhật phạm vi làm được
- [x] `db/migration/V<kế>__task_ai_views.sql` -- `ai.tasks` (tên giá trị, giờ Việt Nam), `ai.task_values`, `ai.task_creations`
- [x] `frontend/src/app/App.tsx`, `features/tasks/` -- nạp lại sau xác nhận, giữ task đang mở và kiểu xem; `ChatPanel.tsx` lời giới thiệu
- [x] test backend theo ma trận và test frontend nạp lại
- [x] ADR chat, `documentation/content.ts`

**Acceptance Criteria:**
- Given task có hạn tạo qua chat, when mở trang Lịch, then thấy như task tạo bằng tay.
- Given câu chi tiêu hoặc lịch, when gửi sau đợt này, then hành vi đợt 1 và 2 không đổi.

## Implementation Notes

- Làm trực tiếp trong worktree `../thanghub-chat` (nhánh `feat/chat-task`), không dùng subagent viết code. Migration là `V21__task_ai_views.sql`.
- App không lưu ngày hoàn thành task, nên "tuần này xong mấy việc" chỉ đếm được theo hạn; lời dặn bắt model nói rõ cách đếm. Không thêm cột vì ngoài kế hoạch.
- Trang Lịch giờ nạp lại cả danh sách task sau xác nhận.

## Plan Change Log

## Review Triage Log

| # | Phát hiện | Mức | Xử lý | Bằng chứng |
|---|-----------|-----|-------|------------|
| 1 | Cột tự thêm trùng nhãn thẻ ("Hạn", "Mô tả"…) đè lên ô có sẵn | medium | patch | Tên cột chỉ bị cấm trùng tên tiếng Anh; nay ghi thêm "(cột riêng)"; có test |
| 2 | Trạng thái mặc định trên thẻ thêm không được ghim | medium | patch | `defaultTo("status")` trong xem trước; có test |
| 3 | Chat khóa task trước giá trị, ngược thứ tự của service | low | reject | Chỉ khi chính chủ xóa giá trị đúng lúc xác nhận; database hủy cả giao dịch nên không ghi sai, thẻ còn chờ; sửa phải thêm nhánh xử lý |
| 4a | Tên có hai dấu cách ghi "(mới)" nhầm; loại có dấu phẩy mất "(mới)" | low | patch | Chuẩn hóa tên như service; chỉ tách phẩy ở Tags; có test |
| 4b | Dòng Tags dài quá 200 ký tự mất "(mới)" | low | reject | Cần rất nhiều tag trên một task |
| 5 | Tìm quá 50 thì mất task đang làm | medium | patch | Chưa xong xếp trước; có test |
| 6 | Ô ngày, checkbox của cột riêng trả về theo cách viết trên thẻ | low | patch | Trả theo dạng công cụ nhận; có test |
| 7 | Thiếu test cho bộ lọc và báo còn nữa | low | patch | Thêm test; giới hạn 30 đã có từ nền đợt 1, không đổi |
| 8 | Hằng không dùng `Shown.EMPTY` | low | patch | Đã xóa |

## Design Notes

Model nói tên (trạng thái, tag, cột), công cụ đổi ra id và từ chối tên lạ kèm danh sách tên có sẵn. Ô cột tự thêm đi trong một tham số chữ chứa JSON `{"Tên cột": "giá trị"}`. Ảnh chụp đích gồm mọi ô của task theo id. Xem trước và thực hiện gọi cùng `TaskService`.

## Verification

**Commands:**
- `cd backend && mvn verify` -- expected: pass, gồm ArchUnit
- `cd frontend && pnpm test && pnpm build` -- expected: pass

**Manual checks (if no CLI):**
- Với key thật: thêm task có hạn, đánh dấu xong, xóa qua chat; xem trang Task và Lịch.

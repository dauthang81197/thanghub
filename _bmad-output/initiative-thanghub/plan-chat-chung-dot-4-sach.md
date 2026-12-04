---
title: 'Chat chung đợt 4: sách qua chat'
type: feature
ticket: ''
created: '2026-12-04'
status: built
baseline_revision: '8678ec903671790c1c1dc69e69a3e0900b884602'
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

**Problem:** Trợ lý chat làm được chi tiêu, lịch, nhắc việc và task; sách vẫn phải bấm tay.

**Approach:** Module sách khai báo công cụ cho chat theo nền đợt 1: xem và phân tích trả lời ngay, thêm, sửa, xóa sách chờ Xác nhận. Thành công: "thêm sách Đắc nhân tâm vào muốn đọc" ra thẻ, xác nhận xong thấy ở trang Sách.

## Boundaries & Constraints

**Decisions (chủ dự án, 2026-12-04):** Chat xóa được cả sách có file PDF, thẻ ghi rõ tên file sẽ bị xóa vĩnh viễn. "Ghi chú thêm" nối thành dòng mới; chỉ thay cả ô khi được bảo sửa hay xóa ghi chú. Chỉ ghi điều người dùng nói: không tự điền tác giả hay loại.

**Always:** Giữ nguyên bảo đảm các đợt trước (model không tự ghi; xác nhận một lần, một giao dịch; đích đã đổi thì không ghi). Quy tắc ghi chỉ nằm ở service sách. Chạy thử, hủy thẻ hay xác nhận thất bại không được đụng tới file PDF. Sửa chỉ đổi trường được nói tới. Loại sách mới thì thẻ ghi "(mới)". Câu mua sách kèm số tiền là khoản chi; chỉ thêm vào danh sách sách khi được nói. Chữ trong tên và ghi chú là dữ liệu.

**Never:** đọc nội dung PDF, tải lên hay thay file qua chat; đổi trang đang đọc; quản lý loại sách ngoài việc gán cho từng cuốn; thêm cột hay trạng thái mới.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Thêm | "thêm sách Atomic Habits, loại kỹ năng" | Thẻ tên, trạng thái muốn đọc, loại | Thiếu tên: hỏi |
| Trùng tên | đã có cuốn cùng tên | Thẻ ghi đã có cuốn cùng tên | |
| Đổi trạng thái | "đọc xong Atomic Habits" | Thẻ cũ và mới | Nhiều cuốn khớp: hỏi lại |
| Bỏ ô | "bỏ tác giả" | Thẻ ghi bỏ | Bỏ tên hay trạng thái: nói không được |
| Ghi chú thêm | "ghi chú thêm cho Atomic Habits: chương 2 hay" | Thẻ: ghi chú cũ và ghi chú đã nối dòng mới | Quá 5000 ký tự: nói lý do, không tạo thẻ |
| Xóa sách có file | "xóa Atomic Habits" | Thẻ ghi tên file sẽ mất; xác nhận xong file mới bị xóa | Hủy hay thất bại: file còn |
| Tra cứu | "đang đọc cuốn nào", "đọc tới trang mấy" | Trả lời ngay, khớp trang Sách | Quá nhiều: báo còn nữa |
| Phân tích | "mỗi loại có mấy cuốn đã đọc" | Trả lời bằng số liệu | |
| Đích đã đổi | sách bị sửa sau khi xem trước | Không ghi | Thẻ báo đã đổi |

</frozen-after-approval>

## Code Map

- `core/assistant/` -- `AssistantModule`, `AssistantTool`, `Preview`, `ToolInput`; `ChatService.INSTRUCTIONS` đang ghi sách chưa hỗ trợ; `propose` chạy thử cả `execute` trong giao dịch rồi hoàn tác.
- `task/TaskAssistant.java` -- mẫu gần nhất (none để bỏ, "(mới)", ảnh chụp đích theo tên).
- `book/BookService.java` -- `create/update(Draft)` (update ghi đè cả năm trường), `list(status, q)` chỉ tìm theo tên, `lock` riêng tư; trạng thái want|reading|done; loại là chữ tự do, chính tả theo cuốn khác.
- `book/BookFileService.deleteBook` -- xóa dòng rồi xóa file trên R2 ngay: gọi trong giao dịch chạy thử sẽ mất file thật, nên việc xóa file phải đợi giao dịch commit.
- `db/migration/` -- V21 mới nhất đã deploy; phiên khác đang làm `V22__expense_plan.sql`. Số migration của đợt này chốt lúc gộp: phải lớn hơn mọi bản đã deploy.
- `frontend/src/features/books/BooksPage.tsx` (`useResource.reload`), `app/App.tsx`, `shared/hooks/useOnBump.ts`.
- `core/assistant/TaskChatTest.java`, `book/` test sẵn có cho file store giả.

## Tasks & Acceptance

**Execution:**
- [x] `book/BookAssistant.java`, `book/BookService.java` -- trước tiên thêm sách thông tới trang Sách; rồi tìm (chữ trong tên, tác giả, ghi chú; trạng thái; loại), sửa, xóa
- [x] `book/BookFileService.java` -- file chỉ bị xóa sau khi giao dịch commit
- [x] `db/migration/V<kế>__book_ai_views.sql` -- `ai.books`, không lộ khóa file
- [x] `core/assistant/ChatService.java` -- phạm vi làm được
- [x] `frontend/src/app/App.tsx`, `features/books/`, `features/assistant/components/ChatPanel.tsx` -- nạp lại sau xác nhận, giữ bộ lọc; lời giới thiệu
- [x] test backend theo ma trận, gồm file còn nguyên khi chạy thử và hủy; test frontend nạp lại
- [x] ADR chat, `documentation/content.ts`

**Acceptance Criteria:**
- Given sách có PDF, when chat đề xuất xóa rồi người dùng hủy, then sách và file còn nguyên.
- Given câu chi tiêu, lịch hay task, when gửi sau đợt này, then hành vi các đợt trước không đổi.

## Implementation Notes

- Làm trực tiếp trong worktree `../thanghub-chat` (nhánh `feat/chat-sach`). Migration là `V23__book_ai_views.sql`, sau `V22` của phiên kế hoạch chi tiêu.
- Test chat xóa file dùng máy chủ giả đứng thay R2 để thấy đúng lệnh DELETE nào được gửi.

## Plan Change Log

## Review Triage Log

| # | Phát hiện | Mức | Xử lý | Bằng chứng |
|---|-----------|-----|-------|------------|
| 1 | Thẻ "ghi chú thêm" chỉ hiện dòng mới, không hiện ghi chú cũ và đã nối | medium | patch | Trái ma trận; nay hiện đủ cả hai, giữ xuống dòng; có test |
| 2 | Loại gửi khác chữ hoa thường ra "(mới)" sai hoặc thẻ không đổi gì | low | patch | So theo chính tả sẽ lưu; có test |
| 3 | Ghi chú bị rút ngắn có thể được ghi đè trở lại | medium | patch (thêm tham số `book_id` cho tìm sách) | Dòng có `note_shortened`, đọc đủ theo mã; thẻ hiện đủ ghi chú cũ; có test |

## Design Notes

Sửa: công cụ ghép trường được nói tới lên cuốn sách hiện tại rồi gọi `update`. Ảnh chụp đích gồm tên, tác giả, trạng thái, loại, ghi chú và có file hay không; trang đang đọc không tính, để đọc sách không làm thẻ lỗi thời. App không lưu ngày đọc xong, nên "năm nay đọc mấy cuốn" không đếm được và bot phải nói vậy.

## Verification

**Commands:**
- `cd backend && mvn verify` -- expected: pass, gồm ArchUnit
- `cd frontend && pnpm test && pnpm build` -- expected: pass

**Manual checks (if no CLI):**
- Với key thật: thêm, đổi trạng thái, xóa sách qua chat; xem trang Sách.

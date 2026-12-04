---
title: 'Chat chung đợt 1: thêm sửa xóa tra cứu phân tích chi tiêu, có xác nhận'
type: feature
ticket: ''
created: '2026-12-04'
status: built
baseline_revision: '0cebfbdd6fa49c15171b3d035a584341d81a18fc'
route: full
route_source: auto
risk: high
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md'
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md'
  - '{project-root}/docs/decisions/adr-ai-ghi-chi-tieu-qua-claude.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Chat chỉ ghi khoản mới ở màn Chi tiêu; không sửa, xóa, tra cứu hay phân tích được, và không dùng chung cho task, sách, lịch.

**Approach:** Đưa chat ra phần dùng chung của app, Claude làm việc qua công cụ do từng module khai báo; đợt này chỉ module chi tiêu. Xem và phân tích trả lời ngay, mọi thay đổi chờ chủ dự án bấm Xác nhận. Thành công: "tháng này ăn uống hết bao nhiêu" ra số khớp dashboard; "xóa khoản phở hôm qua" chỉ xóa sau khi xác nhận.

## Boundaries & Constraints

**Decisions (chủ dự án, 2026-12-04):**
- Thêm, sửa, xóa đều cần xác nhận, kể cả ghi khoản mới; nhiều thay đổi trong một tin xác nhận một lần.
- Không dùng MCP có quyền ghi database: ghi qua công cụ gọi service của app; phân tích khó thì dùng SQL chỉ đọc bằng tài khoản database riêng, chỉ thấy view được phép.
- Chat nhớ các tin gần đây.

**Always:** Model không tự thực hiện hay xác nhận được thay đổi. Xác nhận chạy đúng một lần, trong một giao dịch, kiểm lại dữ liệu; đích đã đổi từ lúc xem trước thì không ghi. `core` không phụ thuộc module nghiệp vụ. Lịch sử cũ giữ nguyên. Một bill một khoản; thiếu danh mục thì tạo mới khi xác nhận. Log không chứa nội dung, số tiền hay SQL. Không giữ giao dịch khi gọi Claude.

**Never:** công cụ cho task, sách, lịch (đợt 2 đến 4); MCP server; SQL ghi; xóa hẳn danh mục (chỉ lưu trữ, theo ADR); xóa lịch sử chat; streaming.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Thêm | "ăn phở 45k" hoặc ảnh bill | Thẻ xem trước; Xác nhận mới ghi | Hủy: không ghi gì |
| Sửa, xóa | "khoản phở hôm qua thành 50k" | Thẻ có giá trị cũ và mới | Nhiều khoản khớp: hỏi lại |
| Ngân sách, mục tiêu, danh mục | "đặt ngân sách ăn uống 3tr" | Thẻ xem trước, ghi khi xác nhận | Vi phạm quy tắc: nói lý do, không tạo thẻ |
| Tra cứu | "tháng này ăn uống bao nhiêu" | Trả lời ngay, khớp dashboard | |
| Phân tích | "so 3 tháng gần nhất theo danh mục" | Trả lời từ SQL chỉ đọc | Chưa cấu hình tài khoản đọc: công cụ khác vẫn chạy |
| SQL nguy hiểm | ghi, nhiều câu lệnh, bảng ngoài view | Database hoặc backend từ chối | Quá 5 giây hay 200 dòng: cắt, báo model |
| Nhớ ngữ cảnh | "đi ăn" rồi "80k" | Thẻ khoản "đi ăn" 80000 | |
| Xác nhận lặp | bấm hai lần, hai tab | Chạy một lần | Lần sau trả trạng thái hiện tại |
| Đích đã đổi | khoản bị sửa trên trang sau khi xem trước | Không ghi | Thẻ báo đã đổi, nhờ nhắn lại |
| Model lặp quá | quá 6 lượt gọi hoặc quá 50 giây | Dừng, không tạo thẻ | 502 problem |

</frozen-after-approval>

## Code Map

- `backend/.../expense/Assistant*.java`, `ClaudeAssistantModel.java`, `ChatMessage*.java` -- chat hiện tại, structured output một lượt; chuyển sang `core/assistant`. Giữ: kiểm ảnh, id từ trình duyệt, số tiền chỉ chữ số, refusal fallback, 503 khi thiếu key.
- `expense/ExpenseService.java`, `BudgetService.java`, `GoalService.java` và controller tương ứng -- toàn bộ quy tắc ghi; công cụ chỉ gọi service.
- `core/category/CategoryService.java` -- tạo, đổi tên, lưu trữ.
- `backend/src/test/java/com/thanghub/ArchitectureTest.java` -- module chỉ phụ thuộc `core`.
- `db/migration/` -- mới nhất V15. Bảng `expense_chat_message` (V14).
- `frontend/src/features/expense/components/chat/`, `api/assistant.ts`, `ExpensePage.tsx` -- chuyển sang `features/assistant`; feature không import nhau (`architecture.test.ts`).
- `frontend/src/app/App.tsx` -- nơi gắn chat; trang đang mở phải nạp lại sau khi xác nhận.
- `deploy/k8s/10-postgres.yaml` -- user `thanghub` là superuser của container; `ci-cd.yml`, `docker-compose.yml`, `.env.example` -- đường đi secret.

## Tasks & Acceptance

**Execution:**
- [x] `core/assistant/` -- `AssistantTool` (đọc hoặc ghi; xem trước; thực hiện), vòng gọi công cụ trên Messages API, lịch sử, thẻ chờ, API gửi, xác nhận, hủy
- [x] `db/migration/V<kế>__core_chat.sql` -- đổi tên bảng chat sang `core_`, bảng `core_chat_action`
- [x] `expense/tools/` -- thêm trước công cụ ghi khoản (đường xuyên suốt), rồi tìm, sửa, xóa khoản; tổng tháng; danh mục; ngân sách; mục tiêu và tiền đã dành
- [x] `core/assistant/QueryTool.java`, migration view schema `ai` và role chỉ đọc -- `DB_RO_PASSWORD`, giới hạn một câu `select`, thời gian, số dòng
- [x] `backend/src/test/java/com/thanghub/` -- ma trận với model giả; test quyền của role đọc trên PostgreSQL thật
- [x] `frontend/src/features/assistant/`, `app/App.tsx`, `features/expense/` -- chat ở mọi màn, thẻ xác nhận, nạp lại trang sau khi ghi
- [x] `ci-cd.yml`, `docker-compose.yml`, `.env.example`, `deploy/README.md` -- secret mới
- [x] `docs/decisions/adr-chat-chung-cong-cu-va-xac-nhan.md`, arch-spine, `documentation/content.ts` -- ghi nhận

**Acceptance Criteria:**
- Given thẻ đang chờ, when tải lại trang, then thẻ vẫn bấm được.
- Given đang ở màn khác Chi tiêu, when mở chat, then dùng được.
- Given chưa đăng nhập, when gọi API chat, then 401.

## Implementation Notes

- Làm trong worktree `../thanghub-chat` (nhánh `feat/chat-chung`) vì phiên khác đang sửa cùng thư mục.
- Khác Code Map/Tasks: thẻ chờ lưu trong cột `actions`/`status` của `core_chat_message` thay vì bảng `core_chat_action` (một thẻ mỗi tin); công cụ chi tiêu gom ở `expense/ExpenseAssistant.java` thay vì thư mục `expense/tools/`.
- Công cụ ghi được chạy thử trong giao dịch bị rollback (kèm các hành động trước đó trong tin) nên quy tắc không bị chép lại; xác nhận so lại ảnh chụp đích theo đúng thứ tự.
- Migration V16 chuyển bảng chat và chép các khoản cũ đã ghi thành dòng trong câu trả lời; V17 tạo view. `QueryTool` tự đảm bảo role và quyền lúc khởi động vì role không nằm trong dump.
- App nạp lại trang đang mở bằng cách tạo lại trang sau khi xác nhận.

## Plan Change Log

## Review Triage Log

Lúc build chủ dự án bỏ qua review; sau khi deploy đã yêu cầu chạy (2026-12-04).

| # | Phát hiện | Mức | Xử lý | Bằng chứng |
|---|-----------|-----|-------|------------|
| 1 | Giới hạn 50 giây bị SDK retry vượt qua | medium | patch | Timeout áp cho từng lần thử; nay tự retry trong thời gian còn lại, có test |
| 2 | Đổi tên danh mục sau xem trước làm `add_entry` lặng lẽ tạo danh mục | medium | patch | `target` rỗng; nay gồm trạng thái danh mục đích, có test |
| 3 | `update_entry` tạo danh mục mới mà thẻ không nói "(mới)" | medium | patch | Cùng gốc với 2 |
| 4 | Tìm chỉ có `to` cũ hơn 90 ngày trả về 0 | medium | patch | `from` mặc định vượt `to`; có test |
| 5 | Lịch sử gửi model chứa chữ "null" | low | patch | Lọc dòng trống |
| 6 | Không bỏ được hạn mục tiêu, thẻ vẫn báo đã làm | medium | patch | Chữ rỗng nghĩa là giữ nguyên; thêm giá trị `none`, có test |
| 7 | Một ô kết quả quá lớn làm đầy bộ nhớ backend | medium | patch, defer phần database | Thêm `maxResultBuffer`, có test; bộ nhớ phía PostgreSQL ghi vào deferred-work |
| 8 | Bỏ `DB_RO_PASSWORD` thì login cũ vẫn dùng được | low | patch | Chuyển `nologin`, có test |
| 9 | PostgreSQL ghi log câu SQL lỗi | medium | patch | `log_min_error_statement = panic` cho role đọc |
| 10 | Xác nhận xong trang bị tạo lại, mất tháng đang xem | medium | patch | Nay chỉ nạp lại dữ liệu trang Chi tiêu, có test |
| 11 | Migration không ghi lại khoản đã xóa, dùng giá trị hiện tại | low | reject | V16 đã chạy trên production, không sửa được; chữ và câu trả lời gốc còn nguyên, giao diện cũ cũng hiện giá trị hiện tại |
| 12 | Thiếu test thời gian, thiếu key, thiếu mật khẩu đọc, model không có fallback | low | patch | `ClaudeClientTest`, `ChatWithoutExtrasTest` |

## Design Notes

Công cụ ghi không ghi trong vòng lặp: backend kiểm đầu vào, lưu hành động chờ kèm ảnh chụp giá trị đích, trả model "đang chờ xác nhận". Kiểm "đúng quy tắc" bằng cùng service, không chép quy tắc sang công cụ. Ngữ cảnh: 10 lượt gần nhất gồm chữ, câu trả lời và kết quả thẻ, không gửi lại ảnh cũ. Role đọc phải đăng nhập riêng: `SET ROLE` trên kết nối chính có thể bị SQL đảo lại. Model và effort giữ như hiện tại, đo token mỗi tin từ `usage`. Tra binding Java cho tool use trong tài liệu SDK; trong một vòng lặp chỉ nối thêm, trả nguyên khối thinking.

## Verification

**Commands:**
- `cd backend && mvn verify` -- expected: pass, gồm ArchUnit
- `cd frontend && pnpm test && pnpm build` -- expected: pass

**Manual checks (if no CLI):**
- Với key thật: hỏi tổng tháng và so với dashboard; sửa rồi xóa một khoản qua chat.

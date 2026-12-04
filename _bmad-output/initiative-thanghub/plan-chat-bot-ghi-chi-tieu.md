---
title: 'Chat bot ghi chi tiêu bằng tin nhắn và ảnh bill'
type: feature
ticket: ''
created: '2026-12-04'
status: built
baseline_revision: 'cafbb9efab8883784de824561a21fced85de25d3'
route: full
route_source: auto
risk: high
review: quick
review_source: pinned
lenses_ran: ['quick']
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md'
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Mỗi khoản chi hằng ngày phải nhập tay qua form.

**Approach:** Màn Chi tiêu có bong bóng chat kiểu Messenger; chủ dự án nhắn chữ hoặc gửi ảnh bill, backend dùng Claude đọc ra các khoản, ghi thẳng vào database và trả lời bằng thẻ khoản đã ghi có nút Sửa, Hoàn tác. Thành công: nhắn "ăn phở 45k" hoặc chụp một bill thì khoản đúng hiện trên dashboard mà không mở form.

## Boundaries & Constraints

**Always:** Khoản do AI đề xuất qua đúng kiểm tra của `ExpenseService`; danh mục mới, các khoản và lịch sử của một tin nhắn ghi trong một giao dịch, không giữ giao dịch khi đang gọi Claude. Tiền VND, ngày mặc định hôm nay giờ Việt Nam. API key chỉ ở backend qua biến môi trường; thiếu key app vẫn chạy. Log không chứa nội dung tin nhắn, ảnh hay số tiền. API cần đăng nhập, lỗi RFC 9457. Dùng được trên điện thoại (chụp bằng camera) và máy tính.

**Decisions (chủ dự án, 2026-12-04):**
- Không danh mục nào khớp: AI tự tạo danh mục mới và nói rõ trong câu trả lời.
- Một bill là một khoản theo tổng thanh toán, ghi chú tên quán.
- Model mặc định `claude-sonnet-5-5`, đổi được bằng `ANTHROPIC_MODEL`.
- Lịch sử chat lưu trong database, gồm cả ảnh bill; tải lại trang vẫn xem được.

**Never:** xóa hay tự dọn lịch sử chat; AI sửa hoặc xóa khoản có sẵn; trả lời tư vấn, báo cáo; Facebook Messenger thật; giọng nói; PDF; đổi ngoại tệ; đụng vào epic task.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Một khoản | "ăn phở 45k" | 1 khoản chi 45000, hôm nay, ghi chú "ăn phở" | |
| Nhiều khoản, ngày tương đối | "hôm qua xăng 50k, cà phê 1tr2" | 2 khoản 50000 và 1200000, ngày hôm qua | |
| Khoản thu | "nhận lương 15tr" | 1 khoản thu 15000000 | |
| Ảnh bill | JPEG/PNG/WebP, có hoặc không kèm chữ | Khoản theo tổng thanh toán và ngày trên bill | Ảnh mờ, không phải bill: không ghi, trả lời lý do |
| Thiếu số tiền / ngoại tệ / không phải chi tiêu | "đi ăn", "20 USD", "chào" | Không ghi; bot hỏi lại hoặc giải thích | |
| Danh mục mới | không danh mục nào khớp | Tạo danh mục (trùng tên không phân biệt hoa thường thì dùng lại), ghi khoản, trả lời nêu tên | |
| Trùng danh mục đã lưu trữ | AI đề xuất đúng tên đó | Không ghi tin đó; bot bảo bỏ lưu trữ hoặc nói danh mục khác | |
| Xem lại lịch sử | tải lại trang | Tin, ảnh, câu trả lời và thẻ khoản theo giá trị hiện tại | Khoản đã xóa: thẻ ghi "đã xóa" |
| Kết quả AI sai | số âm, ngày hỏng, danh mục lạ | Không ghi khoản nào của tin đó | Báo lỗi trong chat |
| Claude lỗi, từ chối, quá hạn, thiếu key | bất kỳ | Không ghi; giữ tin nhắn để gửi lại | 502 hoặc 503 problem; không lưu vào lịch sử |
| File sai | quá lớn, sai loại, tin rỗng | Không gọi Claude | 400 theo trường |
| Hoàn tác | bấm trên thẻ | Khoản bị xóa, tổng tháng cập nhật | Đã xóa rồi: báo không còn |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/com/thanghub/expense/ExpenseService.java` -- `create(Draft)` và `parse` đã kiểm mọi trường; `today()`, `LOCAL_ZONE`. Dùng lại.
- `backend/src/main/java/com/thanghub/expense/ExpenseController.java` -- `EntryView`, `view()` cho phản hồi.
- `backend/src/main/java/com/thanghub/core/category/CategoryService.java` -- `list()`, `create()`; tên không trùng kể cả danh mục đã lưu trữ.
- `backend/src/main/java/com/thanghub/core/web/ApiProblem.java` -- chưa có 502/503.
- `frontend/src/features/expense/ExpensePage.tsx` -- nơi gắn chat; `reload()`, dialog sửa, `entryGone()`; phím tắt `n` đã bỏ qua ô nhập.
- `frontend/src/features/expense/api/entries.ts`, `frontend/src/shared/api/request.ts` -- `deleteEntry`, `requestJson`.
- `frontend/src/architecture.test.ts` -- chỉ `shared` import MUI.
- `frontend/nginx.conf` -- giới hạn body mặc định 1 MB.
- `backend/src/main/resources/db/migration/` -- mới nhất là V13; story 5.2 đang lên kế hoạch có thể lấy số kế, chọn số còn trống lúc code.
- `frontend/src/shared/api/http.ts` -- `apiFetch` gắn bearer, nên ảnh phải tải qua nó rồi tạo object URL.
- `.github/workflows/ci-cd.yml`, `deploy/docker-compose.yml`, `.env.example`, `deploy/README.md` -- đường đi của secret.

## Tasks & Acceptance

**Execution:**
- [x] `backend/pom.xml` -- thêm `com.anthropic:anthropic-java`
- [x] `backend/src/main/resources/db/migration/V<kế>__expense_chat.sql`, `expense/ChatMessage.java`, `ChatMessageRepository.java` -- bảng `expense_chat_message` (vai, chữ, ảnh `bytea`, id khoản đã ghi)
- [x] `backend/src/main/java/com/thanghub/expense/AssistantModel.java`, `ClaudeAssistantModel.java` -- interface và bản gọi Claude (ảnh + chữ, structured output, timeout) để test thay được
- [x] `backend/src/main/java/com/thanghub/expense/AssistantService.java`, `AssistantController.java` -- `POST /api/v1/expense/assistant/messages`: kiểm đầu vào, gọi model, ghi trong một giao dịch, trả câu trả lời và các khoản; `GET .../assistant/messages` (50 tin mới nhất, lấy thêm tin cũ) và `GET .../messages/{id}/image`
- [x] `backend/src/main/resources/application.yml`, `core/web/ApiProblem.java` -- `ANTHROPIC_API_KEY`, `ANTHROPIC_MODEL`, giới hạn kích thước, lỗi 502/503
- [x] `backend/src/test/java/com/thanghub/expense/AssistantIntegrationTest.java` -- ma trận trên với model giả
- [x] `frontend/src/features/expense/api/assistant.ts`, `components/chat/ChatBubble.tsx`, `ChatPanel.tsx`, `resizeImage.ts`, `expense.css`, `ExpensePage.tsx` -- bong bóng, khung chat, lịch sử, thu nhỏ ảnh, thẻ Sửa/Hoàn tác; điện thoại nằm trên tab bar
- [x] `frontend/src/features/expense/ChatPanel.test.tsx` -- gửi, hiện thẻ, hoàn tác, lỗi gửi lại
- [x] `frontend/nginx.conf`, `.env.example`, `deploy/docker-compose.yml`, `.github/workflows/ci-cd.yml`, `deploy/README.md` -- giới hạn body, secret
- [x] `_bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md`, `docs/decisions/adr-ai-ghi-chi-tieu-qua-claude.md` -- ghi nhận dịch vụ trả phí theo lượt và việc gửi dữ liệu cho Anthropic
- [x] `frontend/src/features/documentation/content.ts` -- mục hướng dẫn chat bot

**Acceptance Criteria:**
- Given đang ở màn Chi tiêu, when bot ghi xong, then danh sách và tổng tháng cập nhật không cần tải lại.
- Given đang chờ trả lời, when bấm gửi lần nữa, then không có yêu cầu thứ hai.
- Given chưa đăng nhập, when gọi API chat, then nhận 401.

## Implementation Notes

- Làm trực tiếp trong phiên chính, không giao subagent.
- Bảng `expense_chat_message` giữ mỗi lượt một dòng (tin gửi, câu trả lời, ảnh, id khoản) thay cho cột vai. Migration V14.
- Id tin nhắn do trình duyệt sinh: gửi lại cùng tin không ghi hai lần.
- Story 5.2 làm song song cùng thư mục, đã commit riêng (`5e9a3b2`) sau baseline; không thuộc diff của plan này.
- Chưa gọi Claude thật; `ClaudeAssistantModelTest` chạy client thật với máy chủ giả.
- Sau review: `mvn verify` 248/248, `pnpm test` 166/166, build và `nginx -t` đạt.

## Plan Change Log

## Review Triage Log

Lượt 1 (quick, 2026-12-04): high 0, medium 4, low 6, false 0, maybe-false 0.

| Phát hiện | Mức | Xử lý | Bằng chứng |
|---|---|---|---|
| Gửi trong lúc đang thu nhỏ ảnh làm mất ảnh | medium | patch: khóa Gửi, đổi id khi ảnh xong | `attach` không chặn `submit` khi đang `await` |
| Gửi lại đồng thời cùng id báo 502 | low | patch: đọc lại theo id; nginx chờ 90 s | lỗi trùng danh mục thành `ErrorResponseException`, bỏ qua nhánh trùng id |
| `ANTHROPIC_MODEL` không đặt được ở prod | medium | patch: biến repo, mặc định sonnet | workflow chỉ truyền key, trái quyết định "đổi được" |
| `effort` gửi cho mọi model | low | loại: chỉ xảy ra khi đổi sang model cũ; sửa cần thêm nhánh | `params` không lọc theo model |
| "45.000" bị ghi thành 45 | medium | patch: số tiền chỉ gồm chữ số | `BigDecimal("45.000")` qua được `parseAmount` |
| Thẻ chat cũ sau khi khoản bị xóa ở trang | low | loại: đúng lại khi mở lại hoặc bấm Hoàn tác; sửa cần thêm đồng bộ | `edited` chỉ đặt khi lưu thành công |
| Ảnh tải xong đẩy tin mới khỏi khung | medium | patch: cuộn theo khi đang gần cuối | effect cuộn không phụ thuộc ảnh |
| Mất focus khi đóng, mở lại | low | patch | `autoFocus` chỉ chạy lần đầu |
| id v4 trái quy ước UUID v7 | low | patch: ghi ngoại lệ vào arch-spine | `crypto.randomUUID()` |
| Thêm nút chính và màu primary trái DESIGN.md | low | patch: nút phụ/ghost, bong bóng nền tint | "đúng một nút chính mỗi màn hình" |

## Design Notes

Claude (`claude-sonnet-5-5`, effort `low`) chỉ trả JSON `{reply, entries[{kind, amount, date, category, note}]}`, không có công cụ ghi database; chữ trong ảnh bill vì thế không thể ra lệnh. Prompt gồm ngày hôm nay và tên danh mục đang dùng. Mỗi lần gọi chỉ gửi tin hiện tại, không gửi lịch sử, để rẻ và không ghi lặp; câu hỏi lại cần được trả lời bằng một tin đầy đủ. Ảnh để trong PostgreSQL để backup sẵn có bao luôn (AD-3, AD-7). Ảnh được thu nhỏ ở trình duyệt (cạnh dài tối đa 1568 px, JPEG). Kiểm `stop_reason` trước khi đọc kết quả; bật refusal fallback phía server (`fallbacks: "default"`), tra binding Java trong repo SDK.

## Verification

**Commands:**
- `cd backend && mvn verify` -- expected: pass, gồm ArchUnit
- `cd frontend && pnpm test && pnpm build` -- expected: pass

**Manual checks (if no CLI):**
- Với API key thật: gửi một tin chữ và một ảnh bill, xem khoản trên dashboard.

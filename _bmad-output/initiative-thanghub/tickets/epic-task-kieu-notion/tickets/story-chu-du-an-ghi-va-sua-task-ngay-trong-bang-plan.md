---
title: 'Chủ dự án ghi và sửa task ngay trong bảng'
type: feature
ticket: '1'
created: '2026-12-03'
status: built
baseline_revision: 'ca1d059e0880a15a5056c56330b70db8a98d4b6e'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/initiative-thanghub/tickets/epic-task-kieu-notion/tickets/story-chu-du-an-ghi-va-sua-task-ngay-trong-bang.md'
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md'
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Chuyên mục Task mới chỉ là chữ "Sắp có"; chủ dự án đang quản lý việc ở Notion.

**Approach:** Làm module `task` và trang Task: bảng chín cột như ảnh, sửa tại chỗ, thẻ trên điện thoại, theo 13 tiêu chí của story 5.1 (file story trong `context` là hợp đồng nghiệm thu). Giá trị cột chọn là dữ liệu để story 5.2 sửa được.

## Boundaries & Constraints

**Always:** bảng tiền tố `task_`, UUID v7, `task` chỉ phụ thuộc `core`; giờ nhập và hiện theo Asia/Ho_Chi_Minh, lưu UTC; API cần JWT, lỗi RFC 9457 kèm `field`; chỉ `shared/` import MUI, feature không import feature khác, màu chỉ viết ở `tokens.ts`; cập nhật `/documentation` và `EXPERIENCE.md`.

**Never:** sửa, đổi màu, xóa giá trị; thêm cột; ẩn/hiện cột (story 5.2); lọc, sắp xếp, tìm, board (5.3); nhắc hạn (5.4); trang Lịch (5.5); dùng chung `core_category`.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Tạo | không gửi gì | task tên trống, Status mặc định "Not started", cuối danh sách | — |
| Sửa một ô | chỉ gửi một trường | trường khác giữ nguyên | task đã xóa: 404 |
| Xóa giá trị ô | `null` cho tags, priority, type, effort, ngày, mô tả | ô trống | `status` null: 400 `field=status` |
| Sai cột | id giá trị của Priority gán vào Status, id lạ | không đổi | 400 đúng `field` |
| Giá trị mới | tags hoặc type, tên chưa có | tạo, màu tự gán | tên trống hoặc quá 50: 400 `field=name`; cột khác: 400 `field=property` |
| Trùng tên | khác hoa thường, khoảng trắng thừa; gửi đồng thời | trả giá trị đã có, không tạo thêm | — |
| Ngày | có giờ / không giờ | đọc lại đúng như nhập theo giờ VN | giờ không có ngày, ngày sai: 400 `field=start` hoặc `due` |
| Quá dài | tên > 300, mô tả > 5000 | không đổi | 400 `field=title` / `description` |
| Đếm ngày | tạo ở ba ngày, xóa một task | vẫn đếm được ba | — |
| Chưa đăng nhập | mọi API task | — | 401 |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/com/thanghub/book/*` -- mẫu module CRUD; `core/common/UuidV7`, `core/web/ApiProblem`
- `backend/src/test/java/com/thanghub/ArchitectureTest.java` -- đã có luật cô lập cho `com.thanghub.task`
- `backend/src/main/resources/db/migration/` -- cao nhất V12; Spring Boot 3.5 (Jackson 2)
- `frontend/src/features/books/` -- mẫu feature (`api.ts`, trang, `components/`, `index.ts`)
- `frontend/src/shared/{api,hooks,ui}` -- `requestJson`, `jsonInit`, `FieldError`, `isGone`, `useResource`, `useSubmit`, `useConfirm`, `Dialog`, `ConfirmActions`, `TextField`, `SelectField`; `Badge` mới có ba tông
- `frontend/src/shared/theme/tokens.ts` -- nơi duy nhất viết màu, `PHONE` là dưới 720px
- `frontend/src/app/{navigation.ts,routing.ts,App.tsx,layout/AppLayout.tsx}` -- `COMING_SOON = ["Task"]`, `TABBAR_ITEMS` sáu mục
- `frontend/src/features/expense/expense.css` dòng 75 -- `.section-tabs` đang ẩn trên điện thoại; phải hiện khi bỏ Danh mục, Mục tiêu khỏi thanh tab
- `frontend/src/app/App.test.tsx` quanh dòng 180 -- test thanh tab
- `frontend/src/features/documentation/content.ts` -- mục `sap-co` chỉ còn Task
- `frontend/src/architecture.test.ts` -- luật phân lớp

## Tasks & Acceptance

**Execution:**
- [x] `backend/src/main/resources/db/migration/V13__task.sql` -- bảng giá trị, task, tag của task, nhật ký tạo; gieo giá trị khởi đầu
- [x] `backend/src/main/java/com/thanghub/task/*` -- API liệt kê, tạo, sửa một phần, xóa task; liệt kê và tạo giá trị
- [x] `backend/src/test/java/com/thanghub/task/TaskIntegrationTest.java` -- mọi dòng ma trận, 500 task dưới 3 giây
- [x] `frontend/src/shared/{ui,theme,hooks}` -- huy hiệu theo bảng màu giá trị (sáng, tối), ô chọn nhiều có tạo mới, nhận biết màn hẹp
- [x] `frontend/src/features/tasks/*` -- API, bảng sửa tại chỗ, thẻ và hộp sửa trên điện thoại, xóa có xác nhận, trạng thái trống, lỗi
- [x] `frontend/src/app/*`, `features/expense/expense.css` -- đường `/tasks`, thanh bên, thanh tab năm mục, tab con Chi tiêu hiện trên điện thoại
- [x] `frontend/src/features/tasks/*.test.tsx`, `app/App.test.tsx` -- các tiêu chí giao diện
- [x] `features/documentation/content.ts`, `ux-system-thanghub/EXPERIENCE.md` -- mô tả Task và thanh tab mới

**Acceptance Criteria:**
- Theo 13 tiêu chí của file story, mỗi tiêu chí có kiểm chứng tự động; phần chỉ nhìn được (không cuộn ngang, màu) kiểm tay.
- Given hai ô của cùng một task được sửa liên tiếp thật nhanh, when cả hai lưu xong, then cả hai giá trị đều còn.
- Given bảng 500 dòng, when mở trang, then ô chỉ dựng trình sửa khi được bấm.

## Implementation Notes

Triển khai trực tiếp trong phiên, chỉ dùng subagent cho review. Sau khi vá: `mvn clean verify` xanh (206 test), `pnpm test` 140 xanh, `pnpm build` xanh. Chưa xem trên trình duyệt thật (không cuộn ngang, màu sáng tối, bộ chọn ngày, việc bấm ô ở dòng dưới khi dòng đang sửa thu lại). Chưa commit.

Khác plan: bỏ màu đỏ khỏi huy hiệu giá trị theo DESIGN.md ("High", "Large" dùng hồng) và ghi bảng màu vào DESIGN.md.

## Plan Change Log

## Review Triage Log

Lượt 1 (quick, một reviewer độc lập): high 0, medium 6, low 11, false 0, maybe-false 1. Không hoãn mục nào.

| Verdict | Route | Evidence |
|---|---|---|
| medium | patch | Hai lần sửa một ô đều lỗi thì ô giữ giá trị chưa lưu; giờ khôi phục theo bản máy chủ xác nhận, có test |
| medium | patch | Sửa nhanh cùng ô tags có thể mất giá trị; gửi tuần tự theo task, ô chỉ nhận câu trả lời khi không còn thay đổi chờ |
| low | patch | Tạo giá trị chậm ghi đè lựa chọn mới hơn; dùng lựa chọn hiện tại. Phần "bấm Lưu khi giá trị chưa tạo xong": reject, khó gặp, cần thêm trạng thái |
| low | patch | Lỗi tạo giá trị mất khi ô đã đóng; báo ở ô của bảng, có test |
| medium | patch | Xóa chữ trong ô Task type làm mất loại; bỏ qua sự kiện này, có test |
| medium | patch | Enter trên tên tag đã chọn gỡ tag; bỏ qua, có test |
| medium | patch | Ngày gõ dở trên điện thoại xóa ngày đã lưu; chặn và báo, có test |
| low | patch | Ngày sai hiện chuỗi rác trong lúc chờ; không hiện trước ngày sẽ bị từ chối |
| low | patch | Hộp sửa không đánh dấu ô sai; lỗi gắn theo `field` |
| medium | patch | Xóa lỗi vẫn đóng hộp, mất chữ đang gõ; giữ hộp, có test |
| low | patch | "New" dùng được khi danh sách chưa tải; ẩn cho tới khi tải xong |
| low | patch | Dòng mới tự mở sửa lại khi dựng lại; xóa dấu `fresh` sau lần đầu |
| low | patch | Trình đọc màn hình không nghe được giá trị ô; thêm `aria-describedby` |
| low | reject | Ô chọn có thể lưu ngay khi bấm phím mũi tên trên Windows; chủ dự án dùng macOS và điện thoại, sửa cần thêm trạng thái |
| maybe-false | reject | Bấm ô dòng dưới có thể trượt khi dòng đang sửa thu lại; chưa chạy trên trình duyệt, nếu đúng chỉ gây bấm lại; kiểm khi xem tay |
| low | patch | Giờ "24:00" được nhận; phân tích giờ chế độ chặt, có test |
| low | patch | Huy hiệu đỏ trái DESIGN.md; bỏ đỏ, ghi bảng màu vào DESIGN.md |
| low | patch | Thiếu kiểm chứng tab Mục tiêu, lỗi không gửi được, mục /documentation, nút Thử lại; đã thêm |

## Design Notes

- Bảng: `task_option(id, property, name, color, position, done)`, duy nhất theo `(property, lower(name))`; `property` là chữ (`status`, `tags`, `priority`, `type`, `effort`) để story 5.2 dùng chung cho cột tự thêm. `done` đã có cho "Done" vì 5.2, 5.4, 5.5 dựa vào.
- `task_item` giữ khóa ngoại tới giá trị; tag ở `task_item_tag`. Ngày: `timestamptz` kèm cờ có giờ; không giờ lưu 00:00 giờ Việt Nam.
- Đếm ngày (R9): `task_creation(task_id, created_at)` ghi khi tạo, không bao giờ xóa; task xóa là xóa hẳn.
- Sửa dùng `PATCH` chỉ gửi trường đổi, khóa dòng khi ghi, giao diện thay dòng bằng câu trả lời; nhờ vậy hai ô không đè nhau. API dạng PUT cả đối tượng như các module khác không đủ cho sửa từng ô.
- Điện thoại: "New" tạo task ngay như máy tính rồi mở hộp sửa; đóng hộp thì task tên trống vẫn còn.

## Verification

**Commands:**
- `cd backend && mvn -q verify` -- expected: BUILD SUCCESS (cần Docker)
- `cd frontend && pnpm test && pnpm build` -- expected: xanh

**Manual checks (if no CLI):**
- Trên trình duyệt, máy tính và điện thoại, sáng và tối: bảng, thẻ, thanh tab.

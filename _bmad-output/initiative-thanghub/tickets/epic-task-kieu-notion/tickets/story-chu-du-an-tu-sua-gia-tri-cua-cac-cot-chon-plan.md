---
title: 'Chủ dự án tự sửa giá trị của các cột chọn'
type: feature
ticket: '2'
created: '2026-12-04'
status: built
baseline_revision: 'cafbb9efab8883784de824561a21fced85de25d3'
route: full
route_source: auto
risk: high
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/initiative-thanghub/tickets/epic-task-kieu-notion/tickets/story-chu-du-an-tu-sua-gia-tri-cua-cac-cot-chon.md'
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md'
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Giá trị của các cột Status, Tags, Priority, Task type, Effort level không sửa, sắp, xóa được; chưa đánh dấu được trạng thái nào là xong.

**Approach:** Bấm tiêu đề cột (điện thoại: nút "Cột") mở bảng giá trị để thêm, đổi tên, đổi màu, chuyển lên xuống, đánh dấu xong và xóa kèm thay thế, theo 12 tiêu chí của story 5.2 (file story trong `context` là hợp đồng nghiệm thu).

## Boundaries & Constraints

**Always:** xóa kèm thay thế là một giao dịch (đổi hết task và xóa giá trị, hoặc không gì cả); task mới nhận trạng thái đứng đầu; Status luôn còn ít nhất một; sáu màu hiện có, không đỏ; không đổi schema, dữ liệu task đang có giữ nguyên; `task` chỉ phụ thuộc `core`; JWT, RFC 9457 kèm `field`; chỉ `shared/` import MUI; cập nhật `/documentation` và EXPERIENCE.md.

**Never:** cột tự thêm, ẩn/hiện cột (5.6); lọc, sắp xếp task, tìm, board (5.3); nhắc hạn (5.4); gạch ngang task xong, trang Lịch (5.5); gộp hai giá trị khi đổi trùng tên; kéo thả giá trị; hoàn tác xóa; đổi tên hay xóa cột có sẵn.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Thêm | tên mới, cột bất kỳ trong năm cột chọn | đứng cuối, màu tự gán | trống hoặc >50: 400 `field=name`; cột lạ: 400 `field=property` |
| Thêm trùng | khác hoa thường, thừa khoảng trắng | trả giá trị cũ; bảng giá trị báo "đã có" | — |
| Đổi tên | tên của giá trị khác cùng cột (kể cả hai yêu cầu cùng lúc) | không đổi | 400 `field=name` |
| Đổi chữ hoa | "review" thành "Review" | được | — |
| Đổi màu | màu ngoài sáu màu | không đổi | 400 `field=color` |
| Chuyển | lên/xuống; đã ở đầu/cuối | đổi chỗ với hàng xóm; ở biên thì giữ nguyên | hướng lạ: 400 `field=move` |
| Dấu xong | bật, tắt trên nhiều trạng thái | lưu đúng, được tắt hết | cột khác: 400 `field=done` |
| Số đang dùng | giá trị có 0 hay n task | trả đúng số task | — |
| Xóa không ai dùng | không kèm thay thế | mất | — |
| Xóa đang dùng, thiếu thay thế | kể cả vừa có task dùng sau khi hỏi | không đổi | 409 `field=replacement` kèm số task |
| Thay bằng giá trị khác | cùng cột | mọi task chuyển; tags không lặp, tag khác giữ | thay bằng chính nó, cột khác, không tồn tại: 400 `field=replacement` |
| Để trống | cột được để trống | ô trống, tags chỉ gỡ | Status: 400 `field=replacement` |
| Trạng thái cuối | chỉ còn một, hoặc hai yêu cầu xóa hai cái cuối cùng lúc | luôn còn một | 409 |
| Đã mất | sửa, xóa giá trị đã xóa | không đổi | 404 |
| Ghi task đua với xóa | task đang nhận giá trị vừa bị xóa | task được thay theo, hoặc bị từ chối; không lỗi 500 | 400, lời thường |
| Chưa đăng nhập | mọi API mới | — | 401 |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/com/thanghub/task/TaskOptionService.java` -- `add` đang chỉ cho `tags`, `type`; `COLORS` là sáu màu; thêm sửa, chuyển, đếm, xóa ở đây
- `.../task/{TaskOption,TaskOptionRepository,TaskController}.java` -- entity chỉ có getter; `OptionView` đã có `position`, `done`
- `.../task/TaskService.java` -- `create` lấy trạng thái đầu theo `position`
- `V13__task.sql` -- `task_item.{status,priority,effort,type}_id`, `task_item_tag`, duy nhất `(property, lower(name))`; không thêm migration
- `core/web/ApiProblem` -- `badRequest`, `conflict` (có `field`), `notFound`
- `backend/src/test/java/com/thanghub/task/TaskIntegrationTest.java` -- `refusesABadNewValue` đang đòi 400 cho status, priority, effort: phải đổi; dọn dữ liệu giữ giá trị gieo sẵn
- `frontend/src/features/tasks/{api.ts,useTasks.ts,labels.ts,TasksPage.tsx,components/TaskTable.tsx}` -- `useTasks` giữ `options`, `reload`; tiêu đề cột là chữ thường trong `TaskTable`
- `frontend/src/shared/ui` -- `Dialog` (hỏi bỏ nội dung; gọi `useDialogSaved` sau khi lưu), `ColorBadge`/`BADGE_COLORS`, `TextField`, `SelectField`, `Button`, `ConfirmActions`; chưa có ô đánh dấu
- `frontend/src/shared/hooks/useIsPhone.ts` -- chọn nút "Cột"
- `frontend/src/features/documentation/content.ts` -- mục `task`, bỏ câu "chưa đổi tên, đổi màu hay xóa được giá trị"

## Tasks & Acceptance

**Execution:**
- [x] `backend/.../task/*` -- thêm giá trị cho cả năm cột; `PATCH /options/{id}` (tên, màu, dấu xong, chuyển); `GET /options/{id}/usage`; `DELETE /options/{id}?replacement=<id|none>`; lỗi khi ghi task trỏ giá trị vừa xóa thành 400
- [x] `backend/src/test/java/com/thanghub/task/TaskOptionIntegrationTest.java`, sửa `TaskIntegrationTest` -- mọi dòng ma trận; đếm task theo giá trị trước và sau khi xóa kèm thay thế; 500 task dưới 3 giây
- [x] `frontend/src/shared/ui/form/CheckField.tsx` -- ô đánh dấu dùng chung
- [x] `frontend/src/features/tasks/*` -- bảng giá trị của một cột (thêm, đổi tên, màu, lên xuống, "Mặc định", "Xong", xóa kèm số task và chọn thay thế); tiêu đề cột bấm được; nút "Cột" trên điện thoại; lỗi và nạp lại
- [x] `frontend/src/features/tasks/ColumnValues.test.tsx` -- tiêu chí giao diện 1 đến 11
- [x] `features/documentation/content.ts`, `ux-system-thanghub/EXPERIENCE.md` -- mô tả

**Acceptance Criteria:**
- Theo 12 tiêu chí của file story, mỗi tiêu chí có kiểm chứng tự động; phần chỉ nhìn được (không cuộn ngang) kiểm tay.
- Given dữ liệu mẫu có task dùng nhiều giá trị, when xóa một giá trị kèm thay thế, then tổng số task không đổi và số task của các giá trị không liên quan không đổi.

## Implementation Notes

Triển khai trực tiếp trong phiên, chỉ dùng subagent cho review. Trong lúc build, một phiên khác làm chat bot ghi chi tiêu trong cùng thư mục; không đụng vào phần đó. Kiểm riêng story này trên bản sao sạch từ baseline: backend 229 test xanh, frontend 155 xanh, `vite build` xanh. Trên cây làm việc chung (gồm cả phần của phiên kia): backend 247, frontend 164, xanh. Chưa xem trên trình duyệt thật. Chưa commit.

Khác plan: `Dialog` thêm `unsaved` để hộp giá trị chỉ hỏi khi còn chữ chưa gửi; ghi task giữ khóa `for key share` trên giá trị trước khi khóa task nên không còn deadlock với xóa.

## Plan Change Log

## Review Triage Log

Lượt 1 (quick, một reviewer độc lập): high 0, medium 2, low 9, false 0, maybe-false 0. Không hoãn mục nào.

| Verdict | Route | Evidence |
|---|---|---|
| medium | patch | Lỗi `field=value` không hiện trong hộp sửa task trên điện thoại; lý do không thuộc ô nào thì hiện ở cuối form |
| low | patch | Đổi tên giá trị đã bị xóa mất lý do cùng dòng; báo ở đầu hộp, có test. Phần "bấm Đóng khi tên đang gửi": reject, tên trở về giá trị lưu, sửa cần giữ hộp mở |
| low | patch | Giá trị thay thế đã chọn bị xóa mà nút Xóa vẫn bật; bỏ lựa chọn chết, có test |
| low | patch | Hủy xóa làm Esc hỏi bỏ nội dung, và lưu thao tác khác làm mất bảo vệ chữ đang gõ; hộp giá trị chỉ xét chữ chưa gửi, có test. Mất chữ khi bấm "Cột khác": reject, là bấm chủ động |
| medium | patch | Nút bị khóa trong lúc lưu tên nuốt mất cú bấm kết thúc việc sửa; không khóa nút, giữ chữ gõ thêm, có test |
| low | patch | Mọi lỗi toàn vẹn đều báo "giá trị vừa bị xóa"; chỉ áp cho lỗi khóa ngoại |
| low | patch | Ghi task đua với xóa có thể nhận 409 do deadlock; khóa giá trị trước, test đòi 200 hoặc 400 |
| low | patch | Lưu được nhưng đọc lại lỗi thì báo "không gửi được"; tách hai lỗi |
| low | reject | Tên trùng chỉ có trên máy chủ (thêm ở tab khác) không báo "đã có"; một người dùng, sửa cần đổi đáp ứng API |
| low | patch | Thiếu kiểm "khởi động lại không đem giá trị gieo sẵn về"; thêm test chạy lại migrate |

## Design Notes

- "Menu của cột" là hộp thoại dùng `Dialog` sẵn có, tiêu đề là tên cột; không làm popover neo vào tiêu đề: cùng một thành phần chạy được cho máy tính và điện thoại, và điều khiển được bằng bàn phím. Điện thoại: nút "Cột" mở danh sách năm cột trong cùng hộp thoại. Mỗi thao tác lưu ngay, không có nút "Lưu" chung.
- Xóa, chuyển: khóa mọi giá trị của cột đó bằng câu SQL `for update` (theo thứ tự id) rồi mới đếm và đổi. Phải là `for update` thật, vì khóa ngoại của task chỉ bị chặn bởi mức này (`PESSIMISTIC_WRITE` của Hibernate trên PostgreSQL có thể là `for no key update`). Task ghi chen vào hoặc được thay theo, hoặc vấp khóa ngoại và nhận 400.
- Chuyển lên xuống đánh lại `position` 1..n; mọi nơi sắp theo `(position, id)`.
- Thêm giá trị giữ cách "có thì trả cũ" (200) của story 5.1; bảng giá trị nhận ra id đã có để báo "đã có".
- Sau khi xóa, giao diện nạp lại cả task và giá trị thay vì tự suy ra.

## Verification

**Commands:**
- `cd backend && mvn -q verify` -- expected: BUILD SUCCESS (cần Docker)
- `cd frontend && pnpm test && pnpm build` -- expected: xanh

**Manual checks (if no CLI):**
- Trên trình duyệt, máy tính và điện thoại: bấm tiêu đề cột, đổi tên, chuyển, xóa kèm thay thế; không cuộn ngang trong hộp thoại.

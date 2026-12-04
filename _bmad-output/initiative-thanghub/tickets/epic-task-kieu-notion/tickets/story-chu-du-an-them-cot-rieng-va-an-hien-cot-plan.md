---
title: 'Chủ dự án thêm cột riêng và ẩn hiện cột'
type: feature
ticket: '6'
created: '2026-12-04'
status: built
baseline_revision: '1162a8d621c92f42022f794a7210aec7f527e7ca'
route: full
route_source: auto
risk: high
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/initiative-thanghub/tickets/epic-task-kieu-notion/tickets/story-chu-du-an-them-cot-rieng-va-an-hien-cot.md'
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md'
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Bảng task chỉ có chín cột có sẵn: không thêm được thông tin riêng và không ẩn được cột thừa.

**Approach:** Thêm cột riêng bảy kiểu (chữ, số, chọn một, chọn nhiều, ngày giờ, checkbox, link) với đổi tên, xóa, nhập giá trị, và ẩn hiện mọi cột trừ Task name, theo 11 tiêu chí của story 5.6 (file story trong `context` là hợp đồng nghiệm thu).

## Boundaries & Constraints

**Always:** bảng tiền tố `task_`, UUID v7, module `task` chỉ phụ thuộc `core`; lưu UTC, nhập và hiện theo Asia/Ho_Chi_Minh; mọi API cần xác thực, lỗi RFC 9457 kèm `field`; xóa cột mất hết cùng lúc hoặc không đổi gì; task và giá trị cột có sẵn đã ghi giữ nguyên (chỉ thêm migration, không sửa migration cũ); lựa chọn ẩn hiện lưu trên server; chỉ `shared/` import MUI; đỏ chỉ cho chi và xóa; mục chạm trên điện thoại tối thiểu 44px; cập nhật `/documentation` và EXPERIENCE.md.

**Never:** sắp lại thứ tự cột, đổi kiểu cột (5.8); lọc, sắp xếp, tìm, board (5.3); nhắc hạn (5.4); cột riêng đưa task lên Lịch; đổi tên hay xóa cột có sẵn; dấu "Xong" cho cột chọn riêng; thẻ điện thoại ghi thêm cột riêng.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Thêm cột | tên + một trong bảy kiểu; cả khi chưa có task | cột đứng cuối, task cũ để trống | tên trống, quá 50, trùng cột khác hay cột có sẵn (khác hoa thường, thừa trắng): 400 `name`; kiểu lạ: 400 `kind` |
| Chữ | tới 5000 ký tự; trắng | lưu; ô trống | quá dài: 400 `values.<cột>` |
| Số | `-12,5`, `3.25`, trắng | lưu số; ô trống | chữ, hai dấu thập phân: 400 `values.<cột>` |
| Ngày giờ | ngày, giờ tùy chọn | như Due date | ngày giờ sai: 400 |
| Checkbox | bật, tắt | còn sau tải lại; mặc định tắt | giá trị không phải bật tắt: 400 |
| Link | `http://`, `https://` | lưu, mở tab mới, sửa được | dạng khác (kể cả `javascript:`): 400 |
| Cột chọn riêng | tạo giá trị trong ô; sửa, xóa trong menu | như Priority, Tags; xóa giá trị đang dùng chọn thay thế hoặc "Để trống" | giá trị của cột khác: 400 |
| Xóa cột | có giá trị ở n task | hỏi kèm n; xác nhận: cột, giá trị, danh sách chọn mất; phần khác không đổi | Hủy không đổi |
| Ẩn hiện | cột bất kỳ trừ Task name | mất khỏi bảng, thẻ, hộp sửa; hiện lại đúng chỗ, giá trị còn; chung mọi máy | ẩn Task name hay cột không có: từ chối |
| Cột đã xóa nơi khác | sửa ô, đổi tên, ẩn, thêm giá trị | báo "Cột này không còn nữa", nạp lại | không tạo dữ liệu mồ côi |
| Chưa đăng nhập | API mới | — | 401 |

</frozen-after-approval>

## Code Map

- `backend/src/main/resources/db/migration/` -- cao nhất `V17`; `V13__task.sql` có `task_option(property varchar(40))`, duy nhất `(property, lower(name))`
- `backend/.../task/TaskOptionService.java` -- `COLUMNS` là map cố định cột có sẵn; `add` (không transactional), `update`, `usage`, `delete`/`replace`/`count`, `lockColumn`: mở rộng cho cột chọn riêng; `cleanName` dùng lại cho tên cột
- `.../task/TaskService.java` -- `create`, `update` (`holdValuesOf` giữ khóa giá trị trước khi khóa task), `moment`, `text` dùng lại
- `.../task/{TaskController,TaskItem}.java` -- `TaskView` thêm `values`; `valueVanished`, `busy` đã có
- `backend/src/test/java/com/thanghub/task/{TaskIntegrationTest,TaskOptionIntegrationTest}.java` -- mẫu test; dọn dữ liệu phải gồm bảng mới
- `frontend/src/features/tasks/{api.ts,useTasks.ts,labels.ts,TasksPage.tsx,tasks.css}` -- `useTasks.save` đếm chờ theo khóa của patch; `COLUMNS`, `VALUE_COLUMNS`; `tasks.css` đặt rộng cột bằng `nth-child` (hỏng khi ẩn)
- `.../tasks/components/{TaskTable,TaskCards,TaskForm,ColumnDialog,ColumnValues,cells}.tsx` -- `cells` có `TextCell`, `DateCell`, `ChoiceCell`; `ColumnValues` theo `property`
- `frontend/src/shared/ui` -- `CheckField`, `SelectField`, `TextField`, `ChoiceField`, `ConfirmActions`, `Dialog(unsaved)`; `shared/api` có `FieldError`, `isGone`
- `features/tasks/{TasksPage,ColumnValues}.test.tsx` -- đang đòi tiêu đề chỉ bấm được ở cột chọn và nút "Cột" chỉ trên điện thoại: phải đổi
- `features/tasks/dated.ts` (Lịch dùng) -- không đổi hành vi
- `features/documentation/content.ts` mục `task` (câu "Chưa thêm hay ẩn được cột"), `EXPERIENCE.md` dòng "Task"

## Tasks & Acceptance

**Execution:**
- [x] `db/migration/V18__task_column.sql` -- bảng cột, giá trị, lựa chọn, cột ẩn; `task_option` thêm tham chiếu cột riêng -- xem Design Notes
- [x] `backend/.../task/*`, `features/tasks/{api.ts,useTasks.ts,labels.ts,components/*}` -- đường đi mỏng trước: thêm cột chữ, nhập ở bảng, tải lại còn
- [x] `backend/.../task/*` -- đủ bảy kiểu, giá trị chọn riêng qua API giá trị sẵn có, đổi tên, đếm, xóa cột, ẩn hiện
- [x] `backend/src/test/java/com/thanghub/task/TaskColumnIntegrationTest.java` -- mọi dòng ma trận; đếm task và giá trị cột khác trước, sau khi xóa cột; 500 task × 10 cột dưới 3 giây
- [x] `features/tasks/*` -- ô từng kiểu, hộp sửa, nút "Cột" mọi cỡ màn (thêm, ẩn hiện, mở menu), tiêu đề mọi cột trừ Task name bấm được, đổi tên, xóa, thẻ theo cột ẩn
- [x] `features/tasks/TaskColumns.test.tsx`, sửa test cũ -- tiêu chí giao diện 1 đến 10, 500 task
- [x] `features/documentation/content.ts`, `ux-system-thanghub/EXPERIENCE.md` -- mô tả

**Acceptance Criteria:**
- Theo 11 tiêu chí của file story, mỗi tiêu chí có kiểm chứng tự động; không cuộn ngang trong hộp thoại trên điện thoại, sáng và tối, xem bằng ảnh chụp bản chạy thử.
- Given dữ liệu đã có trước `V18`, when triển khai, then task và giá trị cột có sẵn không đổi.

## Implementation Notes

Triển khai trực tiếp trong phiên, chỉ dùng subagent cho review. Backend `mvn -q clean verify` xanh (315 test, gồm test nâng cấp từ V17 giữ nguyên dữ liệu), frontend 221 test và `pnpm build` xanh. Chạy thử trên máy với bảy cột mẫu, ảnh chụp bảng, hộp "Cột", hộp cột chọn, hộp sửa trên màn 390px (sáng và tối): không phần nào trong hộp thoại cuộn ngang. Chưa bấm tay trên điện thoại thật.

Ngoài plan: trang Task trên máy tính bị cuộn ngang cả trang khi bảng rộng (phần tử đặt tuyệt đối thoát khỏi khung bảng); đặt `position: relative` cho khung. Giá trị trong ô không còn bị bẻ dòng khi nhiều cột.

## Plan Change Log

## Review Triage Log

Lượt 1 (quick, một reviewer độc lập): high 0, medium 0, low 7, false 0, maybe-false 0. Không hoãn mục nào. Sau khi sửa: backend 320 test, frontend 222 test, build xanh.

| Verdict | Route | Evidence |
|---|---|---|
| low | patch | Quy tắc rộng tối thiểu 110px đứng sau đè 180px, 200px của cột riêng; đổi thứ tự |
| low | patch | Tạo giá trị cho cột đã xóa nơi khác không nạp lại; `create` nạp lại và báo, có test |
| low | patch | "Mở link" và ô đánh dấu dưới 44px trên điện thoại; thêm `min-height` |
| low | patch | Id viết hoa được lưu nguyên, ẩn không ăn và để dòng mồ côi; chuẩn hóa id, có test. Chỉ gặp khi gọi API trực tiếp |
| low | patch | Link không có máy chủ (`http://@`) được nhận; siết mẫu, có test |
| low | patch | Tài liệu còn ghi "chín cột", "mọi cột"; sửa |
| low | patch | Thiếu test xóa cột hỏng giữa chừng không đổi gì; thêm |

## Design Notes

- Dữ liệu: `task_column(id, name, kind, position)` duy nhất `lower(name)`; `task_value(task_id, column_id, text_value, number_value numeric, at_value, has_time)` một dòng mỗi ô có giá trị (checkbox: có dòng là bật); `task_value_choice(task_id, column_id, option_id)`; `task_hidden_column(column_key)` với khóa là tên cột có sẵn (`status`, `tags`, …) hoặc id cột riêng. Khóa ngoại tới task và cột đều `on delete cascade`.
- Giá trị chọn riêng nằm trong `task_option` với `property` = id cột và `column_id` tham chiếu `task_column` (cascade), nên thêm giá trị cho cột đã xóa bị chặn ở database. Không nhét vào `task_item_tag`.
- API: `GET/POST /api/v1/task/columns`, `PATCH/DELETE /columns/{id}`, `GET /columns/{id}/usage`, `PUT /hidden/{key}`; task có `values: {<cột>: giá trị}` và `PATCH` task nhận `values` chỉ gồm ô đổi. Số đi qua API bằng chuỗi, tối đa 15 chữ số nguyên và 6 thập phân, giao diện hiện dấu phẩy, không phân nhóm nghìn. Link tối đa 2000 ký tự, phải có máy chủ.
- Giao diện: patch giá trị riêng được đếm chờ theo từng cột, để hai ô sửa liên tiếp không đè nhau.
- Phiên khác đang có bản nháp "chat đợt 2" có thể cũng thêm migration: kiểm số cao nhất trước khi đặt tên file.

## Verification

**Commands:**
- `cd backend && mvn -q verify` -- expected: BUILD SUCCESS (cần Docker)
- `cd frontend && pnpm test && pnpm build` -- expected: xanh

**Manual checks (if no CLI):**
- Chạy thử trên máy với dữ liệu mẫu, ảnh chụp rộng và hẹp, sáng và tối: bảng có cột riêng, cột ẩn, hộp "Cột" không cuộn ngang.

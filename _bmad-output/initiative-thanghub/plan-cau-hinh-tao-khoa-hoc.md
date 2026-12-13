---
title: 'Tách "Tạo khóa học" thành module con trong nhóm Cấu hình'
type: refactor
ticket: ''
created: '2026-12-13'
status: built
baseline_revision: 'e28f3fe9cf56fc75003b6c7d0f6f61cacd0e75d9'
route: oneshot
route_source: auto
risk: low
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context: []
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Soạn khóa học (tạo khóa, bài, tải video) đang là một nút bên trong trang Khóa học, lẫn với phần học; chủ dự án muốn nó là module con riêng, nằm dưới module cha "Cấu hình".

**Approach:** Thêm nhóm "Cấu hình" vào menu sidebar với mục "Tạo khóa học" là trang riêng (`/config/courses`, `?course=<id>` mở một khóa); trang Khóa học chỉ còn để học và chuyển sang trang cấu hình qua các nút sẵn có.

Decision (2026-12-13): nhóm "Cấu hình" ở menu sidebar (không làm trang liệt kê thẻ con, không chỉ tách trang mà chưa có nhóm cha).

</frozen-after-approval>

## Implementation Notes

- Làm trực tiếp, không subagent; chỉ frontend, API và dữ liệu không đổi.
- Section mới `courseAdmin` (`/config/courses`); `CourseAdminPage` trong `features/courses` chọn `ManageCourses` hoặc `ManageCourse` theo `?course=`. `CoursesPage` bỏ `?manage=` và nhận `onManage(courseId?)` để App chuyển trang.
- Đường dẫn cũ `/courses?manage=…` không còn dùng (tính năng vừa ra, không có liên kết ngoài).
- Menu điện thoại (thanh dưới) không đổi; vào trang cấu hình qua nút "Tạo và sửa khóa học" / "Sửa khóa học" ở trang Khóa học.
- Test: thêm 2 test ở `App.test.tsx` (mục menu, mở một khóa, Back, nút Sửa khóa học); `afterEach` của file đưa URL về `/`. Frontend 295 test xanh, `tsc` và `vite build` không lỗi.

## Review Triage Log

**Pass 1 (quick, tự đọc diff, không subagent)**: không có phát hiện.

## Verification

**Commands:**
- `cd frontend && pnpm exec tsc --noEmit && pnpm exec vitest run && pnpm exec vite build` -- expected: xanh

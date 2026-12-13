---
title: 'Khóa học: khóa cha → khóa con → lesson → part'
type: refactor
ticket: ''
created: '2026-12-13'
status: built
baseline_revision: '4d0fb6b802edd6fd8be5da14b46e04d44443e700'
route: full
route_source: auto
risk: high
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Khóa học hiện phẳng (khóa → bài), nhưng chủ dự án tổ chức nội dung theo nhiều tầng: một khóa cha gồm nhiều khóa con, mỗi khóa con có các lesson, mỗi lesson có nhiều part, và chỉ part mới là chỗ học.

**Approach:** Thêm tầng khóa cha và tầng lesson; video và bài điền chỗ trống chuyển xuống part (bấm part là vào màn học như hiện nay). Dữ liệu đang có được chuyển hết sang cấu trúc mới bằng một migration. Cúp, tiến độ và cấu hình theo cấp mới.

**Success signal:** Tạo khóa cha, một khóa con trong đó, một lesson có hai part, mỗi part có video và bài tập; từ Khóa học bấm cha → con → bấm một part để học, nộp bài và thấy cúp; tiến độ và tổng cúp hiện ở cả khóa con lẫn khóa cha. Khóa và bài làm từ trước vẫn còn nguyên, điểm và cúp không mất.

## Boundaries & Constraints

**Always:**
- Decision (2026-12-13): đúng hai tầng khóa: khóa cha chỉ chứa khóa con; chỉ khóa con có lesson. Lesson chỉ chứa part. Video, bài tập, điểm, cúp nằm ở part.
- Decision (2026-12-13): dữ liệu cũ chuyển hết: mỗi khóa hiện có giữ nguyên (cùng id, ảnh bìa, tên, trình độ, mô tả) làm khóa cha; sinh ra một khóa con cùng tên bên dưới; mỗi bài cũ thành một lesson (cùng tên, cùng thứ tự) có đúng một part cùng tên giữ nguyên id, video, bài tập và mọi lần nộp.
- Cúp theo part như cũ (≥50%/80%/100%). Tiến độ "x/y" đếm part có bài tập đã có ≥ 1 cúp; khóa con tổng hợp các lesson của nó, khóa cha tổng hợp các khóa con.
- Module `course` vẫn chỉ phụ thuộc `core`; feature `courses` chỉ dùng `shared`. ID UUID v7 (migration dùng `gen_random_uuid()`), lỗi RFC 9457 kèm `field`.
- Cấu hình soạn khóa nằm ở Cấu hình › Tạo khóa học: tạo khóa cha, khóa con, lesson, part, tải video, soạn bài tập, đổi thứ tự lesson và part.
- Cập nhật `frontend/src/features/documentation/content.ts`.

**Never:**
- Khóa lồng sâu hơn hai tầng; chuyển khóa con sang cha khác; đổi thứ tự khóa con (xếp theo ngày tạo).
- Nhiệm vụ hoàn thành khóa, Study Plan, dạng bài khác (vẫn trong `deferred-work.md`).
- Không đổi cú pháp bài tập `[[đáp án]]`, cách chấm, giới hạn file hay cách phát video.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Di chuyển dữ liệu cũ | 2 khóa, mỗi khóa 2 bài có video, bài tập và lần nộp | 2 khóa cha (cùng id, ảnh), mỗi khóa 1 khóa con cùng tên với 2 lesson, mỗi lesson 1 part (id bằng id bài cũ); điểm, cúp, video giữ nguyên | Migration chạy trên DB rỗng cũng không lỗi |
| Tạo khóa con | `POST /courses` với `parentId` là khóa cha | Tạo khóa con dưới cha | `parentId` là khóa con hoặc không có: 400 `field: parentId` |
| Thêm lesson vào khóa cha | `POST /courses/{cha}/lessons` | 400 `field: courseId` | Không lưu |
| Thêm khóa con vào khóa con | `parentId` trỏ vào khóa con | 400 `field: parentId` | Không lưu |
| Part có video và bài tập | Mở part | Trả video (link ký), đoạn văn, đáp án không lộ; kèm lesson, khóa con, khóa cha để quay về | — |
| Nộp bài của part | `POST /parts/{id}/attempts` | Điểm, cúp như cũ, lưu theo part | Số đáp án lệch: 400 `answers` |
| Tiến độ khóa | Khóa con có 3 part có bài tập, 1 part chỉ video; 2 part đã ≥ 1 cúp | Khóa con `2/3`; khóa cha cộng các khóa con | Khóa không có bài tập: `0/0`, UI ẩn thanh |
| Xóa part, lesson, khóa con, khóa cha | Xóa | Xóa kéo theo tầng dưới và lần nộp; file video, ảnh xóa sau commit; thứ tự còn lại đánh số lại 1..n | Lỗi xóa file chỉ ghi log |
| Đổi thứ tự | `PUT /courses/{con}/order` hoặc `/lessons/{id}/order` | Phải đủ mọi lesson (hoặc part), mỗi cái một lần | Thiếu hoặc trùng: 400 |

</frozen-after-approval>

## Code Map

- `backend/src/main/resources/db/migration/V36__course_tree.sql` (mới; V35 là số lớn nhất ở mọi worktree) -- thêm `crs_course.parent_id`; đổi tên `crs_lesson` → `crs_part` (cột `course_id` → `lesson_id`), tạo `crs_lesson` mới, tạo khóa con và lesson từ dữ liệu cũ, `crs_attempt.lesson_id` → `part_id`.
- `backend/src/main/java/com/thanghub/course/CourseLesson.java` → thành `CoursePart.java` (video, bài tập, `lessonId`); `CourseLesson.java` mới (id, courseId, position, title); `CourseLessonRepository` → `CoursePartRepository`, thêm `CourseLessonRepository`; `Course` thêm `parentId`; `CourseAttempt` đổi `lessonId` → `partId`.
- `backend/src/main/java/com/thanghub/course/CourseService.java` -- hiện lo bài (video, bài tập, nộp, thứ tự): các hàm đó thành của part; thêm hàm lesson (thêm, sửa, xóa, đổi thứ tự), khóa con (kiểm `parentId`), `progress()` tổng hợp theo 3 cấp. `CourseFileService` đổi video sang part, xóa lesson/khóa kéo theo file của mọi part.
- `backend/src/main/java/com/thanghub/course/CourseController.java` -- route mới: `/courses` (chỉ khóa cha), `/courses/{id}` (con hoặc cha), `/courses/{id}/lessons`, `/lessons/{id}` (+`/order`, `/parts`), `/parts/{id}` (+`/source`, `/video`, `/attempts`).
- `backend/src/test/java/com/thanghub/course/CourseIntegrationTest.java` -- viết lại theo cấu trúc mới; thêm test migration (Flyway chạy tới V35, chèn dữ liệu cũ, rồi tới V36); `GapFillTest`, `ArchitectureTest` giữ nguyên.
- `frontend/src/features/courses/` -- `api.ts`, `CoursesPage.tsx` (danh mục khóa cha), trang khóa cha (danh sách khóa con), trang khóa con (lesson kèm các part), `LessonPlayer.tsx` (học một part; "chọn part khác" cùng lesson), `manage/*` (cấu hình nhiều tầng), `CourseAdminPage`.
- `frontend/src/app/` -- chỉ đổi nếu route cần thêm; `frontend/src/features/documentation/content.ts` -- mô tả.

## Tasks & Acceptance

**Execution:**
- [x] `backend/src/main/resources/db/migration/V36__course_tree.sql` -- chuyển dữ liệu theo bảng I/O
- [x] `backend/src/main/java/com/thanghub/course/*` -- entity, repository, service, file service, controller theo Code Map
- [x] `backend/src/test/java/com/thanghub/course/CourseIntegrationTest.java`, `CourseMigrationTest.java` -- test theo bảng I/O
- [x] `frontend/src/features/courses/*` -- api, danh mục cha, trang cha, trang con, màn học part, cấu hình, test
- [x] `frontend/src/features/documentation/content.ts` -- mô tả

**Acceptance Criteria:**
- Given khóa cha có hai khóa con, when mở Khóa học, then thấy các khóa cha theo trình độ; bấm một khóa cha thấy các khóa con kèm tiến độ và cúp; bấm khóa con thấy lesson, mỗi lesson liệt kê các part; bấm part thì vào màn học.
- Given đang học một part, when bấm "Thoát", then về trang khóa con đúng chỗ; Back và tải lại trang đều giữ đúng khóa, lesson, part (query trong URL).
- Given hệ thống đang chạy với dữ liệu cũ, when áp migration, then mọi khóa, bài, video, điểm và cúp cũ còn nguyên dưới cấu trúc mới.

## Implementation Notes

- Làm trực tiếp, không dùng subagent (chủ dự án chưa cho phép lần này); review Quick do chính tôi đọc diff.
- Backend: `CourseLesson` cũ (video, bài tập) thành `CoursePart` (`lessonId`); `CourseLesson` mới chỉ có tên và vị trí; `Course.parentId`; `CourseAttempt.partId`. API `/parts/...` thay `/lessons/...` cho phần học, `/lessons/...` giờ là bài học nhóm part. `CourseView` đổi `doneLessons/gradedLessons` thành `doneParts/gradedParts` và thêm `parentId`, `childCount`.
- Migration V36 đổi tên bảng cũ thành `crs_part` thay vì chép; test `CourseMigrationTest` chạy Flyway tới V35, chèn dữ liệu cũ rồi lên V36 (khóa, ảnh, video, lần nộp giữ nguyên).
- Frontend: `CoursePage` (cha hiện khóa con, con hiện bài học kèm part), `PartPlayer` thay `LessonPlayer`, `manage/ManageLessons` (bài học + part), `CourseForm` bỏ trình độ khi tạo khóa con.
- Đã chạy: course 27 + migration 1 + GapFill 7 + Architecture 7 xanh; frontend 300 test xanh, `tsc`, `vite build` không lỗi. Chưa chạy lại toàn bộ test backend ngoài module `course`. Một test lịch ("goes from a task on the calendar") từng quá 5 giây khi chạy cả bộ, chạy riêng thì xanh.
- Chưa làm: chạy migration trên bản sao dữ liệu thật.

## Plan Change Log

## Review Triage Log

**Pass 1 (quick, tự đọc diff, không subagent)**: không có phát hiện.

## Design Notes

Migration dùng lại bảng cũ để không mất khóa ngoại và không phải chép dữ liệu: `crs_lesson` đổi tên thành `crs_part` (id giữ nguyên nên mọi lần nộp trong `crs_attempt` vẫn trỏ đúng), rồi tạo `crs_lesson` mới cho mỗi part cũ.

```
khóa cũ K ──▶ K (cha, giữ id/ảnh)  ──▶ K' (con, id mới, cùng tên)
bài cũ  B ──▶ lesson B' (id mới, cùng tên, trong K') ──▶ part B (id cũ, vị trí 1)
```

API trả khóa cha với `children`, khóa con với `lessons[{parts[]}]`; mỗi cấp kèm `cups`, `doneLessons` (số part xong), `gradedLessons` (số part có bài tập) như hiện nay.

## Verification

**Commands:**
- `cd backend && mvn -q test -Dtest='Course*Test,GapFillTest,ArchitectureTest'` -- expected: xanh
- `cd frontend && pnpm exec tsc --noEmit && pnpm exec vitest run && pnpm exec vite build` -- expected: xanh

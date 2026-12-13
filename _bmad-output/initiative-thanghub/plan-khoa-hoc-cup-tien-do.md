---
title: 'Khóa học: cúp mỗi bài, tổng cúp và tiến độ hoàn thành khóa'
type: feature
ticket: ''
created: '2026-12-13'
status: built
baseline_revision: '6ef9dc03f6aa3ee56866b8005ec4250046504367'
route: full
route_source: auto
risk: low
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Module Khóa học chỉ cho biết điểm cao nhất của từng bài; người học không thấy mình đã làm được bao nhiêu, nên thiếu động lực quay lại học tiếp (đã ghi ở `deferred-work.md`).

**Approach:** Tính cúp từ điểm cao nhất của mỗi bài (không thêm bảng, không thêm cột), rồi hiện cúp trên từng bài, tổng cúp của khóa và của cả tài khoản, và tiến độ "x/y bài" của khóa; màn nộp bài báo số cúp vừa nhận.

**Success signal:** Làm một bài, được 2 cúp; làm lại tốt hơn thì lên 3 cúp và danh sách bài, thẻ khóa và đầu trang Khóa học đều cập nhật; làm lại kém hơn thì cúp không giảm.

## Boundaries & Constraints

**Always:**
- Decision (2026-12-13): cúp theo điểm cao nhất của bài: đúng ≥ 50% = 1 cúp, ≥ 80% = 2 cúp, 100% = 3 cúp, dưới 50% = 0. Làm lại chỉ làm cúp tăng, không bao giờ giảm.
- Decision (2026-12-13): bài "hoàn thành" khi có ít nhất 1 cúp; tiến độ khóa = số bài hoàn thành / số bài có bài tập (bài chỉ có video không tính vào mẫu số).
- Cúp và tiến độ tính trên server từ `crs_attempt` và bài hiện tại, không lưu; trả kèm API đã có. Module `course` vẫn chỉ phụ thuộc `core`; feature `courses` chỉ dùng `shared`.
- Giao diện theo DESIGN.md: không gradient, không dùng đỏ/xanh lá (dành cho tiền), màu chính chỉ cho nút chính; cúp và thanh tiến độ dùng màu `ink`/trung tính.
- Cập nhật `frontend/src/features/documentation/content.ts`.

**Never:**
- Nhiệm vụ hoàn thành khóa, huy hiệu, tab Study Plan, Khóa học bổ trợ, bảng xếp hạng (vẫn nằm trong `deferred-work.md`).
- Không thêm migration, không đổi bảng `crs_*`.
- Không đổi cách chấm hay cú pháp bài tập.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Ngưỡng cúp | Điểm 1/2, 4/5, 5/5, 1/3 | 1 cúp, 2 cúp, 3 cúp, 0 cúp | — |
| Làm lại kém hơn | Đã 3/3 (3 cúp), nộp lại 1/3 | Bài vẫn 3 cúp; phản hồi `cups: 0`, `bestCups: 3` | — |
| Làm lại tốt hơn | Đang 2 cúp, nộp lại 3/3 | `cups: 3`, `bestCups: 3`; danh sách bài, khóa cập nhật | — |
| Chưa làm | Bài chưa có lần nộp | `cups: 0`, không tính hoàn thành | — |
| Bài sửa sau khi làm | Đã 3/3 trên bài 3 chỗ trống, sau đó bài thành 5 chỗ trống | Cúp giữ theo lần nộp tốt nhất với tổng của chính nó (3/3), không tính lại | — |
| Bài chỉ có video | Bài không có chỗ trống | Không có cúp, không tính vào "y" của tiến độ | — |
| Khóa chưa có bài tập | Mọi bài chỉ có video, hoặc khóa trống | Tiến độ `0/0`: ẩn thanh tiến độ, không chia cho 0 | — |
| Xóa bài đã có cúp | Xóa bài | Tổng cúp và tiến độ của khóa tính lại, không còn cúp của bài đó | — |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/com/thanghub/course/CourseService.java` -- `Stats(bestScore,total,attempts)` thêm `cups`; `statsOf` đã chọn lần nộp tốt nhất, tính cúp từ lần đó; `submit` trả `Marked`; thêm `progress()` gộp theo khóa (cúp, bài hoàn thành, bài có bài tập). Thêm `Cups.of(score,total)` (số nguyên: `score*100 >= total*80`).
- `backend/src/main/java/com/thanghub/course/CourseController.java:40-52,64-110,147-167` -- `CourseView` thêm `cups`, `doneLessons`, `gradedLessons`; `LessonRow` thêm `cups`; phản hồi của `POST /lessons/{id}/attempts` thêm `cups`, `bestCups` (giữ nguyên `score`, `total`, `results`); `list`, `detail`, `update`, `cover` đều đi qua `view(...)` nên thêm tiến độ ở một chỗ.
- `backend/src/main/java/com/thanghub/course/GapFill.java` -- `blanks()` đếm chỗ trống (đã có); không đổi.
- `backend/src/main/java/com/thanghub/course/CourseAttemptRepository.java`, `CourseLessonRepository.java` -- `findByLessonIdIn`, `findAll`; app một người dùng nên không cần truy vấn gộp.
- `backend/src/test/java/com/thanghub/course/CourseIntegrationTest.java` -- mẫu test (store trong bộ nhớ, `accessToken()`); thêm test cho bảng I/O.
- `frontend/src/features/courses/api.ts` -- thêm `cups`, `doneLessons`, `gradedLessons` vào `Course`; `cups` vào `LessonRow`; `cups`, `bestCups` vào `Marked`.
- `frontend/src/features/courses/CoursesPage.tsx` (`Catalog`), `CourseLessonsPage.tsx`, `LessonPlayer.tsx:141-143` (`player-score`), `courses.css` -- nơi hiện cúp và tiến độ.
- `frontend/src/shared/ui/icons/index.ts` -- thêm `TrophyIcon` (`EmojiEventsOutlined`); `shared/ui/ProgressBar.tsx` chỉ có sắc tiền (income/expense/warn), nên không dùng; làm thanh nhỏ trong `courses.css`.
- `frontend/src/features/documentation/content.ts` -- mục `khoa-hoc`.

## Tasks & Acceptance

**Execution:**
- [x] `backend/src/main/java/com/thanghub/course/CourseService.java` -- `Cups.of`, `Stats.cups`, `progress()`, `submit` trả cúp tốt nhất sau lần nộp -- cúp và tiến độ tính một chỗ
- [x] `backend/src/main/java/com/thanghub/course/CourseController.java` -- thêm trường vào `CourseView`, `LessonRow` và phản hồi nộp bài -- đưa ra giao diện
- [x] `backend/src/test/java/com/thanghub/course/CourseIntegrationTest.java` -- test ngưỡng, làm lại tốt/kém hơn, bài sửa sau, bài chỉ có video, tiến độ khóa, xóa bài
- [x] `frontend/src/shared/ui/icons/index.ts` -- `TrophyIcon`
- [x] `frontend/src/features/courses/{api.ts,CoursesPage.tsx,CourseLessonsPage.tsx,LessonPlayer.tsx,courses.css}` -- tổng cúp đầu trang Khóa học, "x/y bài" và thanh trên thẻ khóa, cúp từng bài và tiến độ ở danh sách bài, "Bạn nhận N cúp" khi nộp
- [x] `frontend/src/features/courses/CoursesPage.test.tsx` -- test hiển thị cúp, tiến độ, thông báo sau khi nộp
- [x] `frontend/src/features/documentation/content.ts` -- mô tả cúp và tiến độ

**Acceptance Criteria:**
- Given đã nộp bài 5/5 và bài khác 4/5, when mở Khóa học, then đầu trang ghi tổng 5 cúp và thẻ khóa ghi "2/y bài".
- Given vừa nộp bài đạt cúp mới, when thấy kết quả, then có dòng "Bạn nhận được N cúp" (hoặc "Bạn giữ N cúp" khi không tốt hơn lần trước).
- Given khóa chưa có bài tập, when xem thẻ khóa, then không có thanh tiến độ và không lỗi.

## Implementation Notes

- Làm trực tiếp, không dùng subagent (chủ dự án chưa cho phép lần này); review Quick cũng do chính tôi đọc diff.
- `Cups.of` thành `CourseService.cups(score,total)` (static). `progress()` đọc toàn bộ bài và lần nộp một lượt; `CourseController.view` nhận `Progress` (null → 0/0/0 cho khóa mới).
- Phản hồi nộp bài thành `AttemptView` phẳng: `score,total,results,cups,bestCups,improved`.
- Cúp và "x/y" chỉ tính trên bài hiện có chỗ trống; bài đã sửa thành không còn chỗ trống thì rời khỏi cả tử và mẫu.
- Đã chạy: course 22 test (thêm 6), GapFill 7, Architecture 7 xanh; frontend 273 test xanh, `tsc`, `vite build` không lỗi.

## Plan Change Log

## Review Triage Log

**Pass 1 (quick, tự đọc diff, không subagent)**: high 0, medium 0, low 1.

| # | Finding | Verdict | Route | Evidence / action |
|---|---------|---------|-------|-------------------|
| 1 | Màn nộp báo "Bạn nhận được N cúp" cả khi lần làm lại không tăng cúp (đã 2 cúp, làm lại vẫn 2); plan yêu cầu "giữ" khi không tốt hơn | low | patch | Xác nhận ở `cupsMessage`. Thêm `improved` (cúp tốt nhất sau lần nộp > trước lần nộp) vào `Submitted` và `AttemptView`; test `$.improved` true rồi false |

## Design Notes

Cúp là hàm của lần nộp tốt nhất, nên nằm trong `Stats` cạnh điểm; hai nơi cùng dùng `Cups.of` (danh sách bài, phản hồi nộp) để không lệch nhau. `progress()` đọc toàn bộ bài và lần nộp một lượt (ứng dụng một người dùng, khóa ít), không thêm truy vấn gộp.

```
POST /lessons/{id}/attempts → { score, total, results, cups: 2, bestCups: 3 }
GET  /courses               → [{ …, lessonCount: 5, cups: 7, doneLessons: 3, gradedLessons: 4 }]
```

## Verification

**Commands:**
- `cd backend && mvn -q test -Dtest='CourseIntegrationTest,GapFillTest,ArchitectureTest'` -- expected: xanh
- `cd frontend && pnpm exec tsc --noEmit && pnpm exec vitest run src/features/courses src/app && pnpm exec vite build` -- expected: xanh

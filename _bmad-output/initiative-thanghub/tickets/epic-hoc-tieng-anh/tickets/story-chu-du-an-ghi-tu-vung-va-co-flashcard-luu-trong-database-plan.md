---
title: 'Story 7.4: ghi từ vựng và flashcard lưu trong database'
type: feature
ticket: '4'
created: '2026-12-07'
status: built
baseline_revision: '3989f791cb04d0f98ef8419016b9716d101faeac'
route: full
route_source: auto
risk: low
review: quick
review_source: pinned
lenses_ran: []
review_loop_iteration: 0
context:
  - _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md
  - _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Chủ dự án chưa có chỗ ghi từ vựng đã học; chỉ có bài ôn cho lỗi.

**Approach:** Một ô nhập tự do ở phần Từ vựng của trang Học tiếng Anh. Ghi chú lưu ngay, AI tách thành từng từ (từ, nghĩa tiếng Việt, một câu ví dụ) chạy nền, lưu thành thẻ trong database. Xem, tìm theo từ hoặc nghĩa, sửa, xóa (hỏi xác nhận). Không task, không sự kiện Lịch, không ảnh.

## Boundaries & Constraints

**Always:** `english` chỉ phụ thuộc `core` (dùng `TextGenerator`); ghi chú lưu trước khi gọi AI; thử lại không tạo thẻ trùng (bỏ từ đã có trong cùng ghi chú, không phân biệt hoa thường); mọi API cần đăng nhập, lỗi RFC 9457 kèm `field`; bảng `eng_`, migration V28; log không ghi nội dung ghi chú; thẻ không ảnh vẫn đầy đủ.

**Never:** ảnh flashcard (hoãn), chấm điểm, task ôn từ vựng, ôn giãn cách, phát âm; đổi bài ôn, task, buổi ôn của 7.1–7.3.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Ba từ | "reluctant, ubiquitous, to cope with" | 3 thẻ (từ, nghĩa, ví dụ), tải lại vẫn còn, không task, không sự kiện | Không lỗi |
| AI lỗi | Model không dùng được hoặc trả sai dạng | Ghi chú giữ, trạng thái `failed`, thử lại tạo được, không trùng | Không lỗi |
| Không có từ | Model trả mảng rỗng | Ghi chú `empty`, không thẻ | Không lỗi |
| Tìm | `q` theo từ hoặc nghĩa, không phân biệt hoa thường | Đúng thẻ | Không lỗi |
| Sửa | Đổi nghĩa; bỏ trống từ | Lưu; bỏ trống từ bị từ chối | 400 `field` = word |
| Xóa | Xóa một thẻ | Mất hẳn | 404 nếu không còn |
| Đếm ngày | Thẻ tạo hai ngày khác nhau | Truy vấn ngày theo giờ Việt Nam ra 2 | Không lỗi |
| Rỗng hoặc quá dài | Ghi chú rỗng hoặc hơn 3000 ký tự | Không lưu | 400 `field` = text |
| Chưa đăng nhập | Gọi API | 401 | 401 |

</frozen-after-approval>

## Code Map

- `backend/.../english/VocabGenerator.java` (mới) -- một lời gọi `TextGenerator`, mảng `{word, meaning, example}`; từ nào thiếu trường thì cả lần là `Invalid`.
- `backend/.../english/Vocab*.java` (mới) -- entity `VocabNote`, `Flashcard`, repository, `VocabService`, `VocabController` (`/api/v1/english/vocab`); dùng `EnglishRunner`.
- `backend/src/main/resources/db/migration/V28__english_vocab.sql` -- `eng_vocab_note`, `eng_card`.
- `frontend/src/features/english/components/VocabSection.tsx` (mới), `api.ts`, `EnglishPage.tsx` -- phần Từ vựng.
- `frontend/src/features/documentation/content.ts` -- thêm tính năng 7.4, bỏ "Sắp làm".

## Tasks & Acceptance

**Execution:**
- [x] Migration, entity, generator, service, controller, test tích hợp
- [x] Frontend phần Từ vựng và test
- [x] `content.ts`

**Acceptance Criteria:**
- Given ba từ, then ba thẻ, tải lại vẫn còn, không task hay sự kiện mới.
- Given AI lỗi, then ghi chú giữ và thử lại không trùng.

## Implementation Notes

- Migration V28. Làm trực tiếp, không dùng subagent (chưa được phép). Không cần plan_checkpoint (rủi ro thấp), plan viết gọn.
- Thử lại bỏ từ đã có trong cùng ghi chú (không phân biệt hoa thường); hai ghi chú khác nhau vẫn có thể có cùng một từ.
- Tìm kiếm coi `%`, `_`, `\` là chữ thường.
- Kiểm tra: backend 424 test xanh (thêm EnglishVocabIntegration 9); frontend 278 test, `tsc`, `vite build` sạch.

## Plan Change Log

## Review Triage Log

Không có lens độc lập (chưa được dùng subagent); người build tự rà diff, `lenses_ran` để trống vì lý do đó.

| Verdict | Chỗ xem | Bằng chứng |
|---|---|---|
| low | `VocabService.process` cắt chữ quá dài thay vì từ chối | model là nguồn, không phải người dùng; cắt giữ thẻ dùng được |
| false | Tìm kiếm bị `%` hay `_` đánh lừa | đã escape; test `searchFindsByWord…` kiểm `%` |
| false | Thử lại tạo thẻ trùng | dedupe theo từ trong ghi chú; test kiểm hai lần thử lại còn 2 thẻ |
| false | Khớp bảng I/O | 9 hàng đều có test xanh |

## Design Notes

- Không dùng lại bảng `eng_note` vì ghi chú từ vựng không có bài ôn; hai ghi chú, hai bảng, cùng cách xử lý (lưu trước, nền, `failed` thì thử lại).
- Khởi động lại giữa chừng: ghi chú `processing` của từ vựng cũng thành `failed` như 7.1.

## Verification

**Commands:**
- `mvn -q -f backend/pom.xml test` -- expected: BUILD SUCCESS (cần Docker)
- `npm --prefix frontend test -- --run`, `npm --prefix frontend run build` -- expected: xanh

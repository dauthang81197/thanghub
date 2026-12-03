---
title: 'Phân loại cho sách cần đọc'
type: feature
ticket: ''
created: '2026-12-03'
status: built
baseline_revision: '5c98e5cc65a9ec9386cf4c5ec7b4e784cd56a4ec'
route: full
route_source: auto
risk: low
review: quick
review_source: pinned
lenses_ran: [quick]
review_loop_iteration: 0
context:
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md'
  - '{project-root}/_bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Sách chỉ lọc được theo trạng thái đọc, nên không tách được sách piano với sách kỹ thuật.

**Approach:** Mỗi sách có một ô "Loại" gõ tự do, gợi ý các loại đã dùng; danh sách hiện loại và lọc theo loại. Thành công khi chủ dự án gắn "Piano" cho một cuốn và lọc ra đúng các sách piano.

## Boundaries & Constraints

**Always:** mỗi sách tối đa một loại, được để trống (quyết định của chủ dự án 2026-12-03); loại tạo bằng cách gõ ngay trên sách, loại không còn sách nào thì tự biến mất (quyết định cùng ngày); module `book` chỉ phụ thuộc `core`; mọi API cần JWT, lỗi RFC 9457 kèm `field`; sách cũ vẫn dùng được khi chưa có loại; cập nhật mục "Sách cần đọc" ở `/documentation`.

**Never:** nhiều nhãn; màn quản lý, đổi tên hàng loạt hay danh sách loại cố định; dùng chung `core_category` của chi tiêu; ảnh bìa, đánh giá, tiến độ đọc.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Gắn loại | "  Sách   piano " | lưu "Sách piano" (cắt và gộp khoảng trắng) | — |
| Để trống | rỗng hoặc chỉ khoảng trắng | sách không có loại | — |
| Trùng khác hoa thường | cuốn khác đã có "Piano", gõ "piano" | lưu "Piano" | — |
| Sửa chữ hoa của loại chỉ một cuốn dùng | "piano" thành "Piano" | lưu "Piano" | — |
| Quá dài | hơn 50 ký tự | không đổi dữ liệu | 400 `field=category` |
| Đổi trạng thái, ghi chú, tên | sách đã có loại | loại giữ nguyên | — |
| Lọc | chọn loại, kèm trạng thái và ô tìm | chỉ sách thỏa cả ba | không khớp: "Không có sách nào khớp." |
| Chưa phân loại | có sách thiếu loại | bộ lọc có mục "Chưa phân loại" | — |
| Loại đang lọc biến mất | cuốn cuối đổi loại hoặc bị xóa | bộ lọc về "Mọi loại" | — |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/com/thanghub/book/{Book,BookController,BookRepository,BookService}.java` -- CRUD sách; `Draft` toàn chuỗi để báo lỗi theo tên trường; `parse` và `blankToNull` là chỗ chuẩn hóa
- `backend/src/main/resources/db/migration/` -- cao nhất V11; bảng sách ở `V8__book_book.sql`
- `backend/src/test/java/com/thanghub/book/BookIntegrationTest.java` -- mẫu test API
- `frontend/src/bookApi.ts` -- kiểu `Book`, `BookInput`
- `frontend/src/BooksPage.tsx` -- lọc, tìm ở client; `inputOf` và `onSubmit` của hộp sửa dựng lại cả cuốn cho PUT, `category` phải đi qua cả hai
- `frontend/src/{styles.css,docs-content.ts,BooksPage.test.tsx}` -- `.book-*` quanh dòng 259; `fakeBooks` cần trường mới

## Tasks & Acceptance

**Execution:**
- [x] `backend/src/main/resources/db/migration/V12__book_category.sql` -- cột `category varchar(50)` cho phép null
- [x] `backend/src/main/java/com/thanghub/book/*` -- trường `category` ở entity, body, view; chuẩn hóa và dùng lại cách viết của cuốn khác
- [x] `backend/src/test/java/com/thanghub/book/BookIntegrationTest.java` -- các dòng ma trận phía API
- [x] `frontend/src/{bookApi.ts,BooksPage.tsx,styles.css}` -- ô "Loại" có gợi ý (`datalist`), nhãn loại trên dòng, ô lọc "Loại"
- [x] `frontend/src/BooksPage.test.tsx` -- gợi ý, lọc, giữ loại khi đổi trạng thái và ghi chú, bộ lọc tự về
- [x] `frontend/src/docs-content.ts`, `_bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md` -- mô tả phân loại

**Acceptance Criteria:**
- Given đã gắn loại, when tải lại trang, then loại vẫn còn trên dòng sách và trong ô lọc.
- Given chưa cuốn nào có loại, when mở trang Sách, then không hiện ô lọc "Loại".
- Given điện thoại hẹp dưới 720px, when mở trang Sách, then ô lọc và nhãn loại không làm tràn ngang.

## Implementation Notes

Triển khai trực tiếp trong phiên (chủ dự án chọn build luôn, chỉ dùng subagent cho review). `mvn -q verify` xanh (181 test); `pnpm test` 114 xanh; `pnpm build` xanh. Mục mới ở `/documentation` không ghi số story vì việc này không thuộc ticket nào.

## Plan Change Log

## Review Triage Log

Lượt 1 (quick, một reviewer độc lập): high 0, medium 0, low 5, false 0, maybe-false 0.

| Verdict | Route | Evidence |
|---|---|---|
| low | patch | Loại nhiều cuốn dùng không đổi được chữ hoa bằng cách sửa từng cuốn, vì `spelledAsElsewhere` lấy lại cách viết của cuốn kia; quy tắc nằm trong ma trận nên giữ, đã sửa lời ở `/documentation` |
| low | patch | Đổi chữ hoa của loại đang lọc làm bộ lọc nhảy về "Mọi loại"; khóa lọc đã so không phân biệt hoa thường, thêm test |
| low | reject | Loại gõ dạng Unicode tách dấu (NFD) thành loại riêng; chỉ xảy ra khi dán từ nguồn hiếm, cần thêm chuẩn hóa |
| low | patch | Test "giữ loại" chưa đổi tên sách; đã thêm bước đổi tên |
| low | reject | `frontend/package.json` và `pnpm-lock.yaml` thêm MUI, Emotion: không thuộc thay đổi này (không do build này sửa, `src` không import); không đưa vào commit, báo chủ dự án |

## Design Notes

Loại là một cột chữ trên `book_book`, không có bảng riêng: danh sách loại suy ra từ sách đang có, nên "loại không còn sách thì biến mất" không cần code dọn. Nếu sau này cần đổi tên hàng loạt thì tách bảng bằng một migration.

Lọc theo loại làm ở client như trạng thái và tìm tên; API danh sách không thêm tham số. Số đếm trên các nút trạng thái giữ cách đếm hiện tại (mọi sách).

## Verification

**Commands:**
- `cd backend && mvn -q verify` -- expected: BUILD SUCCESS (cần Docker)
- `cd frontend && pnpm test && pnpm build` -- expected: xanh

**Manual checks (if no CLI):**
- Trên trình duyệt, máy tính và điện thoại: gắn loại, chọn gợi ý, lọc.

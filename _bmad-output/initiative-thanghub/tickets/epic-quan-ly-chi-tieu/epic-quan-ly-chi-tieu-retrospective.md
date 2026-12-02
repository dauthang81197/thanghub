---
epic: epic-quan-ly-chi-tieu
date: 2026-12-02
verdict: accepted-with-open-items
criteria: declared
headless: false
---

# Retrospective: epic-quan-ly-chi-tieu

## Epic summary

Epic [epic-quan-ly-chi-tieu.md](epic-quan-ly-chi-tieu.md) có 4 ticket, tất cả `status: built`, `state: review` (xong build, chưa ai gọi là done). Không có ticket chưa xong (`pending_tickets` rỗng).

| Ref | Ticket | Phạm vi | Commit |
|---|---|---|---|
| 2.1 | Tạo danh mục, ghi khoản, xem danh sách tháng | R1, R3, R5 | `3d047e2` |
| 2.2 | Dashboard tháng | R4 | `59b61b9` |
| 2.3 | Sửa, xóa khoản; đổi tên, lưu trữ danh mục | R2, R3 | `53bc285` |
| 2.4 | Áp thiết kế UI/UX vào frontend (thêm sau khi epic đã refine) | R1–R4 | `7986057`, `c64bf79` |

Mỗi plan có một range riêng: `6e8dce3..3d047e2`, `3d047e2..59b61b9`, `59b61b9..53bc285`, `53bc285..c64bf79` (range cuối suy ra, không ghi). Mỗi range đúng một commit tính năng, chạy `git_evidence.py` được cho cả bốn.

Evidence có: epic file, 4 story + 4 plan, diff và commit, kết quả test chạy lại, ux-system (DESIGN.md, EXPERIENCE.md, mockup). Thiếu: log phiên làm việc, bản retro trước (epic 1 chưa có), không có người review độc lập (cả bốn plan ghi `review: quick`, `lenses_ran: [quick-inline]`).

## Findings

| # | Phát hiện | Nguồn | Xử lý |
|---|---|---|---|
| F1 | Yêu cầu gốc của chủ dự án gồm cảnh báo tương lai và mục tiêu; epic đã tách ra "Parked", chưa có PRD, nên chưa làm. | [epic Notes và Boundaries](epic-quan-ly-chi-tieu.md) | Mở: cần John (`prd-epic`) |
| F2 | Giao diện 2.4 chưa được xem bằng trình duyệt thật (môi trường không có công cụ chụp); sáng/tối và 390px chỉ kiểm bằng test DOM và đọc CSS. | [plan 2.4, Implementation Notes](tickets/story-chu-du-an-dung-giao-dien-chi-tieu-a-thiet-ke-plan.md) | Sửa ngay: chủ dự án chạy `pnpm dev` xem |
| F3 | `EXPERIENCE.md` hứa các thứ code chưa có: băng "Không có kết nối", thông báo "Phiên đã hết hạn" khi refresh thất bại, tự định dạng số tiền khi rời ô, menu ba chấm trên điện thoại, nút trống "Thêm khoản". Code dùng nút luôn hiện và "Thêm khoản đầu tiên". Tìm "Không có kết nối", "Phiên đã hết", `onLine` trong `frontend/src` không thấy. | [EXPERIENCE.md#state-patterns](../../ux-system-thanghub/EXPERIENCE.md), `frontend/src/ExpensePage.tsx` | Sửa spec hoặc code (xem A3) |
| F4 | `ExpensePage.tsx` từ 164 dòng (2.1) lên 615 dòng, chứa trang, dashboard, hai form, danh sách, hàng khoản; trước 2.4 đã 380 dòng. Chưa lỗi, nhưng task kế tiếp (Task, Sách) sẽ khó dùng lại hộp thoại và form. | `git_evidence` 2.1 và 2.4, `frontend/src/ExpensePage.tsx` | Hoãn: tách file khi thêm module thứ hai |
| F5 | Cả bốn story chỉ được tự review (`quick-inline`); các sai sót thật lộ ra ở lúc build (route sai 404 ở 2.2, race đổi tháng ở 2.2). Không có lens độc lập nào xem biên giữa các ticket (ví dụ 2.4 đổi DOM của 2.1–2.3, 11 test phải sửa). | bốn plan, Review Triage Log | Chấp nhận ở mức hobby, nhưng ghi lại |
| F6 | Khi 2.4 đổi DOM, test cũ phải sửa theo (`ExpensePage.test.tsx` +130 −18). Hành vi cũ vẫn có test, 28/28 xanh. | `git_evidence` 2.4, `pnpm test` | Chấp nhận |
| F7 | Phần trăm thanh tỷ lệ tính bằng số thực ở frontend (`Number(i.total)/sum`). Chỉ để vẽ, không dùng cộng tiền; tổng và chuỗi tiền vẫn từ server. | `frontend/src/ExpensePage.tsx` (`CategoryTotals`) | Chấp nhận, đã nêu ở Design Notes 2.4 |
| F8 | Đo OKR-1 (số ngày/tuần có ghi nhận) mới dừng ở mức kiểm tra bằng SQL trong test, chưa có chỗ nào cho chủ dự án xem. | `ExpenseIntegrationTest.java:241-246` | Chấp nhận: "Done when" chỉ đòi "đếm được từ dữ liệu" |

## Behavior verification

Chạy lại ngày 2026-12-02 trên bản `c64bf79`:
- Backend: `mvn verify` 59 test xanh (38 chi tiêu, 13 đăng nhập, 5 ArchUnit, 3 UUID v7), PostgreSQL 16 qua Testcontainers, gồm test 2.000 khoản dưới 3 giây.
- Frontend: `pnpm test` 28 test xanh, `pnpm build` xanh.
- Không chạy: toàn bộ luồng trên trình duyệt thật với Google login và nginx; giao diện sáng/tối, 390px. Chưa quan sát.

## Previous-retro follow-through

Không có retro trước: epic nền tảng (`epic-nen-tang-sso-cicd`) chưa có file retrospective, nên không có mục hành động để kiểm tra.

## Action items

| # | Việc | Chủ | Loại |
|---|---|---|---|
| A1 | Chạy `pnpm dev` với backend, xem dashboard sáng/tối, 1180px và 390px, thử ghi/sửa/xóa khoản và quản lý danh mục; báo chỗ lỗi (F2). | Chủ dự án | Kiểm tra tay |
| A2 | Gọi John (`prd-epic`) cho cảnh báo tương lai và mục tiêu chi tiêu (F1). | Chủ dự án với John | Đề xuất |
| A3 | Hòa giải `EXPERIENCE.md` với code (F3): hoặc bỏ/ghi "hoãn" cho băng offline, thông báo phiên hết hạn, định dạng số khi rời ô, menu ba chấm; hoặc thêm story nhỏ làm các mục đó. Việc sửa ticket/spec do Sofia và Sally áp, không tự ghi. | Sally, Sofia | Đề xuất sửa spec |
| A4 | Đóng ticket 2.1–2.4 sang done sau khi A1 qua. | Chủ dự án với Sofia | Quyết định đóng |
| A5 | Tách `ExpensePage.tsx` (Dialog dùng chung, `EntryForm`, `EntryList`) trước khi làm module Task (F4). | Dev (bmad-build) | Đề xuất làm sau |
| A6 | Bài học quy trình: khi một story đổi DOM của các story trước, ghi rõ trong plan danh sách test sẽ sửa, và nhờ một lens review độc lập (`bmad-code-review`) nếu dự án chuyển sang nhiều người dùng (F5, F6). | Chủ dự án | Bài học |

Các mục A3 và A5 là đề xuất chờ người áp, retro không tự thực hiện.

## Decision records

Ứng viên: "Danh mục chỉ lưu trữ, không xóa; khoản đang thuộc danh mục lưu trữ vẫn giữ nó khi sửa" ([plan 2.3, Design Notes](tickets/story-chu-du-an-sua-xoa-khoan-va-oi-ten-luu-tru-danh-muc-plan.md), commit `53bc285`). Khó đảo ngược (đổi sau sẽ phải migrate dữ liệu), có đánh đổi thật (không khóa các khoản cũ). Chưa có ADR nào ghi quyết định này. Đề xuất `docs/decisions/adr-danh-muc-chi-luu-tru.md`. Chưa viết, chờ người dùng duyệt.

Các quyết định khác (hộp thoại tự viết, xóa hẳn khoản, tiền dạng chuỗi) không qua bài kiểm tra "khó đảo ngược và gây bất ngờ".

## Acceptance verdict

**accepted-with-open-items** (tiêu chí khai báo trong epic file).

Done when:
1. "Nhập một khoản chi và thấy tổng theo danh mục của tháng": đạt, có test backend và frontend (2.1, 2.2).
2. "Sửa hoặc xóa khoản đó thì tổng đổi đúng": đạt (2.3, test sửa và xóa).
3. "Đếm được từ dữ liệu số ngày/tuần có ghi nhận": đạt ở mức dữ liệu (F8).

R1–R5 và C1–C4 có test chạy qua; không còn ticket chưa xong. Còn mở: F1 (cảnh báo, mục tiêu chưa làm, đã ghi Parked), F2 (chưa xem giao diện thật), F3 (lệch giữa spec UX và code).

## Open questions

- Giao diện thật có đạt ý bạn không (sau A1)? Câu trả lời có thể đòi chỉnh 2.4.
- Cảnh báo tương lai và mục tiêu muốn làm như thế nào: ngưỡng chi theo danh mục, mục tiêu tiết kiệm, hay khác? Cần John.
- Có làm băng offline và thông báo phiên hết hạn ở mức hobby không, hay bỏ khỏi spec?

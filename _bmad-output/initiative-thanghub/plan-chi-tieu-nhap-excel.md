---
title: 'Chi tiêu: nhập sổ Excel và xem tổng quan nhiều tháng'
type: feature
ticket: ''
created: '2026-12-04'
status: built
baseline_revision: '11e5536eedb98a066e5b1eaa3a367beee3d79ba3'
route: full
route_source: auto
risk: medium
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

**Problem:** Dữ liệu thu chi nhiều tháng đang nằm trong sổ Excel cá nhân, module Chi tiêu chưa có cách nhập vào và chưa có màn tổng hợp nhiều tháng như sheet Dashboard.

**Approach:** Thêm nhập file `.xlsx` (đọc sheet "Giao dịch", xem trước rồi xác nhận) và một tab tổng hợp nhiều tháng: theo tháng, theo danh mục × tháng, theo ngày. Tín hiệu thành công: nhập file thật trên máy, thu, chi và tiết kiệm của từng tháng trong app khớp sheet Dashboard.

## Boundaries & Constraints

**Always:** Tiền tính bằng numeric/BigDecimal, API trả chuỗi. Nhập là một giao dịch DB: hoặc vào hết các dòng hợp lệ, hoặc không gì cả. Xem trước không ghi gì. File tải lên không được lưu lại. Repo công khai: không commit file Excel, số liệu hay ghi chú thật; test dùng sổ giả tạo trong code.

**Quyết định về tiết kiệm:** thêm hai loại khoản "Gửi tiết kiệm" (`saving`) và "Rút tiết kiệm" (`withdraw`), số tiền luôn dương. Hai loại này không tính vào thu, chi, ngân sách, dự báo hay cảnh báo. Tổng quan tháng và tab tổng hợp hiện "Tiết kiệm (gửi − rút)" và tỷ lệ trên thu (thu bằng 0 thì không hiện tỷ lệ). "Chênh lệch" vẫn là thu − chi. Form ghi tay, danh sách khoản và trợ lý chat đều hỗ trợ hai loại. Khi nhập: "Chi" + danh mục "Tiết kiệm" số dương thành gửi, số âm thành rút; số âm hoặc 0 ở chỗ khác là dòng lỗi. Không liên kết với mục tiêu tiết kiệm.

**Never:** Đợt này không làm các màn Kế hoạch tiết kiệm, Quỹ dự phòng, Dự báo đến Tết, Cảnh báo, mức mục tiêu chi mỗi ngày; không xuất Excel, không sao lưu R2/Drive (đã ghi ở `deferred-work.md`). Không tính công thức Excel, không đọc sheet khác "Giao dịch". Không đổi `expense_goal`/`expense_goal_deposit`.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Xem trước | `.xlsx` có sheet "Giao dịch", cột Ngày, Loại, Danh mục, Số tiền, Ghi chú | Số dòng sẽ nhập, số trùng, danh mục sẽ tạo mới, dòng lỗi kèm số dòng và lý do, tổng theo tháng | Không ghi |
| Nhập lại cùng file | Đã nhập trước đó | 0 dòng mới | Trùng = cùng ngày, loại, danh mục, số tiền, ghi chú; đếm theo số lần (file có 2, DB có 1 thì thêm 1) |
| Dòng tổng kết cuối sheet, dòng trống | Cột Ngày không phải ngày và cột Loại trống | Bỏ qua, không tính là lỗi | |
| Dòng sai | Có Loại nhưng thiếu/sai ngày, số tiền, loại hoặc danh mục | Không nhập dòng đó, liệt kê trong xem trước | Các dòng khác vẫn nhập được |
| Danh mục | Tên khớp không phân biệt hoa thường; chưa có thì tạo; đã lưu trữ thì vẫn dùng | | |
| File sai | Không phải xlsx, hỏng, thiếu sheet hoặc cột, quá 2 MB, quá 5000 dòng | Không nhập gì | 400/413 với câu tiếng Việt |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/com/thanghub/expense/ExpenseService.java` -- `parseAmount` (dương, numeric(14,2)), `KINDS`, `summarize`, `parseMonth`, `LOCAL_ZONE`; dùng lại luật kiểm tra.
- `.../expense/ExpenseEntryRepository.java` -- `totals`, `history` (chỉ `kind = 'expense'`).
- `.../expense/BudgetService.java` -- ngân sách, cảnh báo, dự báo lấy từ `summarize`.
- `.../expense/ExpenseController.java` -- `SummaryView`, `EntryView`.
- `.../expense/ExpenseAssistant.java` -- mô tả `ai.expense_entries`, tham số kind, `total(found, …)`, `kind()`.
- `.../core/category/CategoryService.java` -- `list`, `create`; module khác chỉ đi qua đây (`ArchitectureTest`).
- `.../core/web/ApiProblem.java` -- `badRequest`, `tooLarge`.
- `backend/src/main/resources/application.yml` -- multipart đang 50 MB cho sách; giới hạn 2 MB phải tự kiểm trong code. `resolve-lazily: true`.
- `backend/src/main/resources/db/migration/` -- mới nhất V19; `expense_entry.kind` có check constraint (V3), `varchar(10)`.
- `frontend/src/features/expense/` -- `ExpensePage.tsx` (tabs), `app/routing.ts` + `app/navigation.ts` (đường dẫn tab), `api/entries.ts`, `labels.ts`, `components/dashboard/*`, `useExpenseData.ts`.
- `frontend/nginx.conf` -- body mặc định 6 MB, đủ.
- `frontend/src/features/documentation/content.ts` -- ghi chức năng mới.

## Tasks & Acceptance

**Execution:**
- [x] `backend/pom.xml` -- thêm Apache POI `poi-ooxml` -- đọc xlsx.
- [x] `backend/.../expense/WorkbookReader.java` -- đọc sheet "Giao dịch" theo tên cột thành dòng hợp lệ và dòng lỗi; ngày là ô ngày Excel, không lệch múi giờ.
- [x] `backend/.../expense/ImportService.java`, `ImportController.java` -- `POST /api/v1/expense/import/preview` và `/import` (multipart); khử trùng, tạo danh mục, ghi trong một transaction.
- [x] `backend/.../expense/ReportService.java` + controller -- `GET /api/v1/expense/report?from&to` (tối đa 24 tháng): theo tháng (thu, chi, tiết kiệm, tỷ lệ, chi TB/ngày), danh mục × tháng, chi theo ngày.
- [x] `backend/.../db/migration/V20__expense_saving_kind.sql` -- check constraint của `expense_entry.kind` nhận thêm `saving`, `withdraw`.
- [x] `ExpenseService.java`, `ExpenseController.java`, `ExpenseAssistant.java` -- nhận hai loại mới; `Summary` thêm tiết kiệm ròng; nhãn và mô tả công cụ chat (gồm tổng khi tìm khoản và overview) -- khoản tiết kiệm không lọt vào thu/chi.
- [x] `frontend/src/features/expense/` (`api`, `labels.ts`, `EntryForm`, `EntryRow`, `StatCards`, màu Badge) và mọi nơi khác đang giả định chỉ có hai loại -- hiện và ghi được gửi/rút.
- [x] `frontend/src/features/expense/` -- tab "Tổng hợp" (bảng + biểu đồ cột CSS/SVG, không thêm thư viện), hộp thoại "Nhập Excel"; dùng được ở 375px.
- [x] test backend (sổ giả tạo bằng POI) cho mọi dòng trong matrix; test frontend cho nhập và tab mới.
- [x] `content.ts`, `EXPERIENCE.md` -- mô tả chức năng.

**Acceptance Criteria:**
- Given đã chọn file, when xem trước rồi đóng hộp thoại, then dữ liệu không đổi.
- Given đã xác nhận nhập, when mở Tổng quan và Tổng hợp, then các khoản của mọi tháng hiện ra mà không cần tải lại trang.
- Given chi tính theo ngày, when tính chi TB/ngày của tháng đang dở, then chia cho số ngày đến ngày có dữ liệu mới nhất, tháng đã qua chia cho số ngày của tháng.

## Implementation Notes

- Làm trực tiếp, không dùng subagent viết code (chưa được người dùng cho phép).
- Chi TB/ngày: tháng chứa khoản mới nhất (của toàn bộ dữ liệu) chia đến ngày đó, kể cả khi lịch đã sang tháng sau; đúng cách sheet Dashboard tính.
- Báo cáo mặc định lấy từ tháng đầu đến tháng cuối có khoản, giữ 24 tháng mới nhất; UI chưa chọn khoảng.
- Nhập giữ `pg_advisory_xact_lock` để hai lần nhập song song không ghi trùng. Chuỗi được chuẩn hóa NFC trước khi so.
- Apache POI 5.4.1.
- Đã nhập sổ thật bằng một test tạm (đã xóa): 162 khoản, 0 dòng lỗi; thu, chi, tiết kiệm, chi TB/ngày của 3 tháng và 27 ô danh mục × tháng khớp sheet Dashboard; xem trước lần hai ra 0 khoản mới.
- Backend `mvn test` pass. Frontend build pass, 230/231 test; test thời gian 500 task (`TaskColumns`) trượt khi máy tải nặng, pass khi chạy riêng file đó.
- Màu biểu đồ là token của DESIGN.md; ở nền tối validator dataviz báo ngoài dải độ sáng, bù bằng nhãn và số cạnh từng thanh.
- Đã xem trên Chrome 1280px (sáng, tối) và 375px với backend giả trả dữ liệu thật, không lỗi JS, không tràn ngang.

## Plan Change Log

## Review Triage Log

Lượt 1 (quick): high 0, medium 2, low 8, false 0, maybe-false 0. Không có intent_gap, bad_plan, defer.

| Phát hiện | Verdict | Route | Bằng chứng / xử lý |
|---|---|---|---|
| Esc/bấm nền đóng hộp khi đang ghi | medium | patch | `unsaved` trả false nên `onClose` chạy ngay; nay bỏ qua khi `busy === "writing"` |
| UI tự trừ tiết kiệm bằng số thực | low | patch | Trái luật "API trả chuỗi"; thêm `netSaving` vào `MonthView` |
| Giới hạn 2 MB/5000 dòng không chặn bộ nhớ khi POI dựng cả sổ | low | reject | Đúng khi đọc code (chưa đo); chỉ chủ dự án tải file của mình, sổ thật 170 KB, sửa cần bộ đọc streaming |
| Một ngày gõ nhầm năm tương lai đẩy tháng thật khỏi báo cáo | medium | patch | `to` lấy từ ngày lớn nhất; nay lấy ngày lớn nhất không sau hôm nay, có test |
| Overview của chat thiếu tỷ lệ tiết kiệm | low | patch | Thêm `savingRate` |
| Skeleton còn ba thẻ | low | patch | Thêm thẻ thứ tư |
| EXPERIENCE.md còn ghi ba thẻ | low | patch | Sửa ba chỗ |
| Trái DESIGN.md: màu primary cho tiết kiệm, số 24px, mô tả thẻ/huy hiệu cũ | low | patch | Tiết kiệm dùng màu chữ trung tính; thẻ hai cột giữ 28px; cập nhật DESIGN.md |
| Chỉ hiện 50 dòng lỗi | low | patch | Hiện hết trong danh sách cuộn |
| Test ngân sách không kiểm ngân sách | low | patch | Đặt ngân sách rồi kiểm đã chi 0, không cảnh báo |

Sau khi sửa: backend 340 test pass, frontend 231 test pass, build pass.

## Design Notes

Nhập đọc file hai lần (xem trước và ghi) thay vì lưu file tạm trên server: đơn giản, không trạng thái; lúc ghi tính lại trùng.

## Verification

**Commands:**
- `cd backend && ./mvnw test` -- expected: pass
- `cd frontend && pnpm test && pnpm build` -- expected: pass

**Manual checks:**
- Chạy local, nhập `docs/theo_doi_tiet_kiem.xlsx` (không commit), so thu, chi, tiết kiệm từng tháng với sheet Dashboard.

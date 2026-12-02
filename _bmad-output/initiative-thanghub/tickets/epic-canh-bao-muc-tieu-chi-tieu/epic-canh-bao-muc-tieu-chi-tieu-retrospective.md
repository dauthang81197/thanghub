---
epic: epic-canh-bao-muc-tieu-chi-tieu
date: 2026-12-02
verdict: accepted-with-open-items
criteria: declared
headless: false
---

# Retrospective: epic E06 Cảnh báo và mục tiêu chi tiêu

## Epic summary

Epic [epic-canh-bao-muc-tieu-chi-tieu](epic-canh-bao-muc-tieu-chi-tieu.md), 4 story, cả bốn `done`; không có story nào còn `built` hay chưa xong (`pending_tickets` rỗng).

| Story | Nội dung | Trạng thái | Phạm vi commit (baseline của plan → commit) |
|---|---|---|---|
| 6.1 | Ngân sách tháng và cảnh báo sắp chạm, vượt | done | `1a62fea..9dd2201` (1 commit) |
| 6.2 | Dự báo cuối tháng và nhắc ghi chi tiêu | done | `9dd2201..9987c44` (1 commit) |
| 6.3 | Mục tiêu tiết kiệm và thu nhập | done | `9987c44..12189e3` (1 commit) |
| 6.4 | Cảnh báo chi bất thường | done | `12189e3..f070f70` (1 commit) |

Mỗi range là một commit, không merge (`git_evidence.py`: 4 commit, `merge_count` 0, `binary_revisions` 0). Baseline của plan 6.3 và 6.4 ghi dạng SHA ngắn, 6.1 và 6.2 dạng đầy đủ; cả bốn đều nằm trên lịch sử của `HEAD`.

**Bằng chứng có:** file epic, 4 story, 4 plan (kèm Implementation Notes, Review Triage Log), PRD epic `prd-epic-canh-bao-muc-tieu`, diff và commit, retro trước (epic 2).
**Bằng chứng thiếu:** log phiên làm việc (không có), nên phần bài học quy trình dựa vào plan và commit; không có lần chạy giao diện trong trình duyệt thật.

Kích thước thay đổi lớn nhất (từ `git_evidence.py`, cộng cả epic): `BudgetIntegrationTest.java` +349, `GoalsPanel.tsx` +307, `BudgetPanel.tsx` +299, `BudgetService.java` +278, `GoalIntegrationTest.java` +265, `ExpensePage.test.tsx` +253.

## Findings

Nguồn lấy từ file và commit nêu trong từng dòng. Phạm vi review: bốn góc Phase 2 làm nội tuyến trên diff của 4 commit, không dùng subagent và không gọi `bmad-review` (thu hẹp, ghi lại ở đây). Các số đo kích thước và đếm dòng là đo thật (`wc -l`, `git_evidence.py`).

### Spec so với code (spec-to-implementation)

| # | Phát hiện | Nguồn | Xử lý |
|---|---|---|---|
| F1 | **"OKR-1 đọc được từ dữ liệu" chưa có gì chứng minh.** `Done when` của epic và R7 ("đo OKR-1 và hiệu quả cảnh báo/nhắc từ dữ liệu có sẵn") không có story, truy vấn hay test nào làm. Dữ liệu nền có (`expense_entry.created_at`), nhưng không có cách đọc: `grep -i okr` trong `backend/src` và `frontend/src` không ra gì. Story 6.1 và 6.2 chỉ phủ phần "dưới 3 giây". | `epic-canh-bao-muc-tieu-chi-tieu.md` (R7, Done when mục cuối); không có mã tương ứng | **Defer, cần quyết:** viết một truy vấn hoặc màn xem nhỏ, hoặc ghi chấp nhận "đọc bằng SQL tay" |
| F2 | **Ẩn cảnh báo chi bất thường không hiện lại khi mức đổi**, chỉ hiện lại sang tháng mới. Khóa ẩn là (tháng, danh mục, `unusual`); R2 và story 6.4 tiêu chí 4 nói "cho tới khi mức đổi hoặc sang tháng mới". Cảnh báo ngưỡng của 6.1 thì đúng (sắp chạm lên vượt là khóa khác). Đã ghi trong triage của plan 6.4 và báo người dùng khi hoàn thành. | `…-uoc-bao-khi-mot-danh-muc-chi-cao-bat-thuong-plan.md` (Review Triage Log); `BudgetService.addUnusual` | **Accept hoặc sửa theo quyết định của chủ dự án**; mặc định accept |
| F3 | **Hợp đồng thiết kế không phản ánh phần mới.** `EXPERIENCE.md` và `DESIGN.md` chưa có thẻ ngân sách, băng cảnh báo, tab Mục tiêu, chấm báo, hộp thoại số tiền, màu `--warn` (đã thêm vào `styles.css`). Lần commit cuối của `EXPERIENCE.md` là `7986057`, trước epic này. Cộng với A3 của retro trước (băng offline, thông báo hết phiên, menu ba chấm) vẫn chưa hòa giải. | `git log -- …/EXPERIENCE.md`; `frontend/src/styles.css` (`--warn`) | **Fix now (đề xuất cho Sally và Sofia)**, spec không tự sửa |
| F4 | Mọi tiêu chí còn lại của 6.1–6.4 và `Done when` đều có test chạy qua; không thấy yêu cầu bị bỏ sót hoặc hành vi thêm ngoài spec. Hai lệch nhỏ đã biết: `DELETE …/deposits/{id}` trả 200 kèm mục tiêu (các DELETE khác trả 204) vì giao diện cần tiến độ mới; `Alert.amount` mang nghĩa "mức ngân sách" ở cảnh báo ngưỡng nhưng "mức thường" ở cảnh báo bất thường. | `GoalController.deleteDeposit`; `BudgetService.addUnusual` | **Accept** (đã ghi) |

### Kích thước và cấu trúc

| # | Phát hiện | Nguồn | Xử lý |
|---|---|---|---|
| F5 | **`BudgetService` (278 dòng) gom nhiều trách nhiệm**: ngân sách, cảnh báo ngưỡng, bất thường, dự báo, nhắc ghi, mục tiêu thu nhập, ẩn cảnh báo. `BudgetController` cũng trả hết qua `GET /budgets` (trường `forecast`, `reminder`, `income`, `alerts` lẫn cảnh báo không liên quan ngân sách). Mỗi story chỉ thêm một phần nên không story nào thấy tổng. | `BudgetService.java` (+278 qua 4 commit), `BudgetController.BudgetsView` | **Defer:** tách `AlertService` hoặc `DashboardInsights` trước khi thêm loại cảnh báo thứ năm |
| F6 | **`ExpensePage.tsx` vẫn 649 dòng** (615 ở `1a62fea`, 649 từ story 6.3); A5 của retro trước (tách file) chưa làm. Epic này giữ được kích thước bằng cách đặt phần mới vào `BudgetPanel.tsx` (299) và `GoalsPanel.tsx` (307), nhưng file gốc vẫn chưa tách. | `wc -l frontend/src/ExpensePage.tsx`; `git show 12189e3:…` | **Defer**, nhắc lại A5 |
| F7 | Kiến trúc: không vi phạm. `ArchitectureTest` (5 test) xanh; module `expense` chỉ dùng `core.category`, `core.common`, `core.web`. Migration V5–V7 theo tiền tố `expense_`. | `mvn verify` ở HEAD | Sạch (đã kiểm) |

### Trùng lặp

| # | Phát hiện | Nguồn | Xử lý |
|---|---|---|---|
| F8 | **Hàm `accessToken()` đăng nhập giả chép nguyên văn trong 5 lớp test tích hợp** (`ExpenseIntegrationTest`, `BudgetIntegrationTest`, `BudgetForecastIntegrationTest`, `GoalIntegrationTest`, `UnusualSpendingIntegrationTest`), cùng với khối `@SpringBootTest` và container. Mỗi story chép từ story trước. | các file test trên | **Fix now (nhỏ):** rút ra lớp cơ sở hoặc helper dùng chung |
| F9 | **Bộ định dạng tiền `vnd`/`money`/`plain` chép ở 3 nơi frontend** (`ExpensePage.tsx`, `BudgetPanel.tsx`, `GoalsPanel.tsx`). | ba file trên | **Fix now (nhỏ):** một `format.ts` |
| F10 | Backend dùng lại đúng chỗ cần: `ExpenseService.parseAmount` (thêm tham số tên trường) cho mục tiêu và ngân sách; cơ chế ẩn cảnh báo dùng chung cho `near`, `over`, `unusual`. | `ExpenseService.parseAmount`, `BudgetService.dismiss` | Tốt, không việc |

### Các lens review (adversarial, trường hợp biên, khoảng trống kiểm chứng)

| # | Phát hiện | Nguồn | Xử lý |
|---|---|---|---|
| F11 | **Test frontend dùng backend giả tự tính cảnh báo** (`fakeBackend` trong `ExpensePage.test.tsx` lặp lại ngưỡng 80/100%), nên có thể lệch khỏi backend thật mà vẫn xanh. Chưa có test nào chạy giao diện với backend thật. Một lần lệch thật đã xảy ra giữa chừng: test chấm báo của 6.1 chập chờn vì kiểm tra trước khi ngân sách tải xong (đã sửa ở commit 6.2). | `ExpensePage.test.tsx` (`fakeBackend`); `App.test.tsx` | **Defer:** dùng `bmad-qa-generate-e2e-tests` cho luồng ngân sách |
| F12 | **Điều hướng mới chưa có test**: liên kết "Mục tiêu" trên thanh tab điện thoại, tab "Mục tiêu" trong `ExpensePage`, và chấm báo khi mở thẳng `/documentation` (chấm chỉ có sau khi `ExpensePage` đã chạy ít nhất một lần). | `App.tsx`, `ExpensePage.tsx` | **Defer** |
| F13 | **Chạy đua hiếm gặp** nếu bấm hai lần rất nhanh: ẩn cảnh báo và đặt ngân sách kiểm tra "đã có chưa" rồi mới ghi; chỉ mục unique bắt được nhưng người dùng sẽ thấy lỗi 500 thay vì thành công. Một người dùng nên khả năng thấp. | `BudgetService.dismiss`, `BudgetService.write` | **Accept** (ghi để biết) |
| F14 | **Quét toàn bảng khi đọc**: `BudgetService.view` đọc cả `expense_budget` và `expense_income_target`; `GoalService.get` đọc mọi khoản đã dành rồi lọc. Ổn với một người dùng, tăng tuyến tính theo số tháng và mục tiêu. Có test 2.000 khoản dưới 3 giây ở cả 6.1, 6.2, 6.4. | `BudgetService.effectiveAmounts`, `GoalService.get` | **Accept** đến khi chậm |
| F15 | **Chưa ai xem giao diện bằng mắt**: không có công cụ trình duyệt trong các phiên, và A1 của retro trước (chạy `pnpm dev`) vẫn chưa được báo là đã làm. | báo cáo hoàn thành của 6.1–6.4 | **Fix now (chủ dự án)** |

### Mẫu và quy trình

| # | Phát hiện | Nguồn | Xử lý |
|---|---|---|---|
| F16 | Quy ước "xong chức năng ghi vào `/documentation`" được giữ: `docs-content.ts` đổi trong cả 4 commit. | `git_evidence.py` (`docs-content.ts` 4 commit) | Tốt |
| F17 | Plan 6.2–6.4 ghi "không hỏi duyệt plan vì `hitl: false`, rủi ro thấp", plan 6.1 có hỏi. Hợp lý theo cờ của ticket, nhưng một người đọc sau sẽ thấy cách làm không đồng nhất. | Implementation Notes của plan 6.2, 6.3, 6.4 | **Accept** |
| F18 | Một story đổi dữ liệu mà test của story trước phụ thuộc lại gây lỗi vặt (tiêu đề tài liệu trùng tên làm test heading ở App.test bắt hai phần tử, 6.3 và 6.4). Cùng loại với bài học A6 của retro trước. | `App.test.tsx`; Review Triage Log của plan 6.3 | **Bài học** (xem Action items) |

## Behavior verification

Chạy lại ở HEAD (`f070f70`) trong phiên retro này:

- `cd backend && mvn -q verify`: 120 test, 0 lỗi, 0 fail (Testcontainers PostgreSQL 16; gồm các test tải 2.000 khoản dưới 3 giây ở `BudgetIntegrationTest`, `BudgetForecastIntegrationTest`, `UnusualSpendingIntegrationTest`).
- `cd frontend && pnpm test`: 54 test xanh; `pnpm build` xanh.

**Không thực hiện:** chạy ứng dụng với giao diện thật trong trình duyệt (đăng nhập Google, đặt ngân sách, ghi khoản đến 80% và 100%, ẩn cảnh báo, tạo mục tiêu, kiểm tra sáng/tối và điện thoại). Không có công cụ trình duyệt trong môi trường này và đăng nhập Google cần người dùng. Test xanh không thay thế việc này (F11, F15).

## Previous-retro follow-through

Retro trước: [epic-quan-ly-chi-tieu-retrospective.md](../epic-quan-ly-chi-tieu/epic-quan-ly-chi-tieu-retrospective.md).

| Việc (chủ) | Đã làm? | Bằng chứng |
|---|---|---|
| A1 Chạy `pnpm dev` xem dashboard, thử ghi/sửa/xóa (Chủ dự án) | Không tìm thấy bằng chứng | Không có commit hay ghi chú nào báo kết quả; vẫn mở (F15) |
| A2 Gọi John viết prd-epic (Chủ dự án với John) | Đã làm | commit `7f7f9bd`; PRD `prd-epic-canh-bao-muc-tieu` |
| A3 Hòa giải `EXPERIENCE.md` với code (Sally, Sofia) | Chưa | `git log -- EXPERIENCE.md` chỉ có `7986057`; gộp vào F3 |
| A4 Đóng ticket 2.1–2.4 sang done (Chủ dự án với Sofia) | Đã làm | commit `cd92f61` |
| A5 Tách `ExpensePage.tsx` (Dev) | Chưa | 615 dòng ở `1a62fea`, 649 ở HEAD (F6) |
| A6 Bài học: ghi test sẽ sửa khi story đổi DOM của story trước; review độc lập nếu nhiều người dùng (Chủ dự án) | Một phần | Plan 6.1–6.4 ghi test đã sửa trong Implementation Notes và Triage; vẫn xuất hiện lỗi vặt (F18) |

## Action items

| # | Việc | Chủ | Loại |
|---|---|---|---|
| B1 | Chạy `pnpm dev` với backend, xem: thẻ Ngân sách, băng cảnh báo (sắp chạm, vượt, bất thường, nhắc ghi), chấm báo, tab Mục tiêu, thẻ Mục tiêu thu nhập; sáng/tối, 1180px và 390px. Gộp A1 chưa làm (F15). | Chủ dự án | Kiểm tra tay |
| B2 | Quyết định cách "đọc OKR-1 từ dữ liệu": viết một truy vấn hoặc màn xem nhỏ (story mới, qua Sofia) hay chấp nhận đọc bằng SQL tay và sửa `Done when` cho khớp (F1). | Chủ dự án với Sofia | Quyết định, đề xuất sửa spec |
| B3 | Hòa giải `EXPERIENCE.md` và `DESIGN.md` với phần đã làm: thẻ ngân sách, băng cảnh báo, tab Mục tiêu, chấm báo, hộp thoại số tiền, token `--warn`, cùng các mục A3 còn treo (F3). Spec do Sally và Sofia áp, retro không tự ghi. | Sally, Sofia | Đề xuất sửa spec |
| B4 | Rút `accessToken()` và khối cấu hình test tích hợp ra một lớp cơ sở dùng chung (F8) và gom bộ định dạng tiền frontend vào một file (F9). Một story nhỏ hoặc chung với việc tách ở B5. | Dev (bmad-build) | Đề xuất làm sau |
| B5 | Trước khi thêm loại cảnh báo mới hoặc module Task: tách `BudgetService` thành phần ngân sách và phần cảnh báo/gợi ý (F5) và tách `ExpensePage.tsx` (F6, A5). | Dev (bmad-build) | Đề xuất làm sau |
| B6 | Thêm test cho luồng ngân sách chạy với backend thật (`bmad-qa-generate-e2e-tests`) và test điều hướng "Mục tiêu" và chấm báo khi mở `/documentation` (F11, F12). | Dev | Đề xuất làm sau |
| B7 | Nếu muốn cảnh báo bất thường hiện lại khi chi tăng thêm: cho khóa ẩn có bậc (ví dụ theo bội số của mức thường); nếu không, giữ nguyên (F2). | Chủ dự án | Quyết định |
| B8 | Bài học quy trình: khi một story thêm nội dung vào trang dùng chung (như `/documentation`) hoặc đổi dữ liệu mà test các story trước cũng đọc, ghi trong plan danh sách test bị ảnh hưởng, và chạy cả bộ test hai lần liên tiếp để lộ test chập chờn (F11, F18). | Chủ dự án | Bài học |

B3, B4, B5 và B6 là đề xuất chờ người áp; retro không tự thực hiện.

## Decision records

Hai quyết định trong plan đủ điều kiện làm ADR (khó đảo ngược, bất ngờ nếu không có ngữ cảnh, là kết quả của đánh đổi thật, và chưa có `adr-*.md` ghi lại; thư mục `docs/decisions/` hiện chỉ có `adr-danh-muc-chi-luu-tru.md`). Chủ dự án đã duyệt cả hai:

1. **Ngân sách và mục tiêu thu theo kiểu "từ tháng này trở đi"**, mỗi dòng một tháng hiệu lực, dòng `amount` null là hủy, thay vì một dòng cho mỗi tháng. Plan [6.1](tickets/story-chu-du-an-at-ngan-sach-thang-va-uoc-bao-khi-sap-cham-hoac-vu-plan.md) (Design Notes), commit `9dd2201`; dùng lại cho mục tiêu thu ở `12189e3`. Vì sao: đặt một lần có hiệu lực các tháng sau mà không phải sao chép; lý do ghi trong Design Notes của plan 6.1.
2. **Tiền đã dành cho mục tiêu tiết kiệm là bảng riêng** (`expense_goal_deposit`), không phải khoản thu hay chi, nên không đổi tổng của dashboard. Plan [6.3](tickets/story-chu-du-an-at-muc-tieu-tiet-kiem-va-thu-nhap-va-theo-doi-tien-plan.md) (Boundaries và Design Notes), commit `12189e3`. Vì sao: story 6.3 yêu cầu "tiền đã dành là dữ liệu riêng, không phải khoản thu/chi".

Trạng thái: **cả hai được chủ dự án duyệt và đã viết**: [adr-ngan-sach-hieu-luc-tu-thang.md](../../../../docs/decisions/adr-ngan-sach-hieu-luc-tu-thang.md) và [adr-tien-da-danh-la-du-lieu-rieng.md](../../../../docs/decisions/adr-tien-da-danh-la-du-lieu-rieng.md). ADR 1 ghi rõ plan không nêu lý do chọn mô hình; ADR 2 lấy lý do từ Boundaries của story 6.3. Không quyết định nào khác đạt tiêu chuẩn: cảnh báo tính khi đọc đã nằm trong PRD (C4).

## Acceptance verdict

**accepted-with-open-items**, tiêu chí **declared** (epic có Requirements R1–R7 và `Done when`).

Bằng chứng:

- Cả 4 ticket `done`, không ticket nào chưa xong.
- Bốn trong năm mục `Done when` có test chạy qua: ngân sách và cảnh báo 80%/100% (`BudgetIntegrationTest`), dự báo từ ngày 5 và nhắc sau 2 ngày (`BudgetForecastIntegrationTest`), mục tiêu tiết kiệm và thu nhập (`GoalIntegrationTest`), chi bất thường chỉ khi đủ 3 tháng (`UnusualSpendingIntegrationTest`); tải dưới 3 giây với 2.000 khoản cũng có test ở ba lớp trên.
- Mục thứ năm chưa trọn: phần "OKR-1 đọc được từ dữ liệu" chưa có gì chứng minh (F1). Đây là lý do verdict là "với việc còn mở" thay vì "accepted".
- Hành vi chạy thật: 120 test backend và 54 test frontend xanh ở HEAD, build xanh; chưa chạy giao diện trên trình duyệt (B1).
- Không có phát hiện chặn nào còn mở; các phát hiện còn lại đều được định tuyến (fix now, defer, accept).

Chủ dự án xác nhận verdict này (2026-12-02).

## Open questions

- Chủ dự án có muốn cảnh báo chi bất thường hiện lại khi chi tăng thêm không (B7, F2)?
- OKR-1 sẽ đọc bằng cách nào: màn xem, truy vấn đã chuẩn bị sẵn, hay SQL tay (B2, F1)?
- Chuyển dư ngân sách sang tháng sau (E06-OQ-1) vẫn mở, không chặn.

---
title: 'Chi tiêu: kế hoạch tiết kiệm, quỹ dự phòng, dự báo đến Tết và cảnh báo'
type: feature
ticket: ''
created: '2026-12-04'
status: built
baseline_revision: '8678ec903671790c1c1dc69e69a3e0900b884602'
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
  - '{project-root}/_bmad-output/initiative-thanghub/plan-chi-tieu-nhap-excel.md'
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Các sheet "Kế hoạch tiết kiệm", "Quỹ dự phòng", "Dự báo đến Tết" và "Cảnh báo" của sổ Excel chưa có màn tương ứng trong module Chi tiêu.

**Approach:** Lưu một bộ giả định sửa được (điền lần đầu từ file Excel); mọi bảng dự báo và cảnh báo tính lại từ giả định đó và các khoản đã ghi. Tín hiệu thành công: với giả định của sổ, các kỳ lương, mốc quỹ dự phòng và trần ngày khớp công thức trong sổ, trừ phần loại danh mục nêu dưới.

## Boundaries & Constraints

**Quyết định:**
- Giả định lần đầu đọc từ file Excel theo nhãn cột A, đổ vào form để xem và sửa; chỉ ghi khi bấm lưu. Ô không tìm thấy thì để người dùng gõ.
- Tiết kiệm hiện có = số dư mốc + gửi − rút của các khoản có ngày sau ngày mốc và không sau hôm nay.
- Chỉ giữ kế hoạch đang chạy: giả định hiện tại, khoản phải trả, ghi chú quy tắc, các kỳ lương từ kỳ bắt đầu dự báo. Không tái hiện bảng giai đoạn tháng 9–10 và kế hoạch riêng tháng 11; ngân sách danh mục dùng tính năng Ngân sách có sẵn.
- "Chi sinh hoạt thực tế" = các khoản chi, trừ những danh mục người dùng đánh dấu đã trừ sẵn (mặc định "Tiền nhà"). Gửi tiết kiệm không phải khoản chi.
- Cảnh báo hiện cả trong tab mới và băng cảnh báo đầu Tổng quan (tháng hiện tại, ẩn được, tính vào chấm đỏ).

**Always:** Tiền tính bằng BigDecimal, API trả chuỗi, tiền tính ra làm tròn đến đồng. "Hôm nay" theo giờ Việt Nam. Repo công khai: không commit file, số liệu hay ghi chú thật; test dùng số giả.

**Never:** Không xuất Excel, không sao lưu R2/Drive (đợt 3). Không thêm công cụ chat cho kế hoạch. Không lưu file tải lên. Không lưu con số tính được.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Chưa có kế hoạch | Chưa lưu giả định | Tab mời "Điền từ Excel" hoặc "Nhập tay"; không cảnh báo | |
| Đọc từ Excel | Sổ có các sheet kế hoạch | Trả giá trị tìm được và tên ô thiếu; không ghi | File sai, quá 2 MB: 400/413 tiếng Việt; thiếu cả ba sheet: 400 |
| Lưu giả định sai | Số âm, % ngoài 0–100, ngày lương ngoài 1–28, số tháng ngoài 1–60 | Không lưu | 400 nêu tên trường |
| Ngoài ngày lương | Hôm nay bất kỳ | Kỳ hiện tại = [ngày lương gần nhất, ngày lương kế) | |
| Kỳ chưa bắt đầu | Kỳ ở tương lai | Chi thực tế, dư thực tế, chênh lệch hiện "–"; tổng thực tế chỉ cộng kỳ đã bắt đầu | |
| Quá ngày Tết | Không còn kỳ trước Tết sau kỳ bắt đầu | Bảng dự báo trống kèm câu nhắc sửa ngày Tết; quỹ và cảnh báo vẫn chạy | |
| Ngày cuối kỳ | Số ngày còn lại 0 | "Mức cần giữ/ngày" là "Đã hết kỳ" | |
| Chi sinh hoạt tối thiểu bằng 0 | Chi thiết yếu 0 | Không tính số tháng đủ sống, % mục tiêu | Không chia cho 0 |

</frozen-after-approval>

## Code Map

- `backend/src/main/java/com/thanghub/expense/BudgetService.java` -- `view` dựng `alerts`, `dismiss` kiểm level/scope; `Alert` record.
- `.../expense/BudgetController.java` -- `AlertView`, `/alerts/dismiss`.
- `.../db/migration/V7__expense_alert_unusual.sql` -- mẫu mở rộng check level; `level varchar(10)`, `scope varchar(40)`; mới nhất khi viết kế hoạch V20.
- `.../expense/WorkbookReader.java`, `ImportController.java` -- `clean`/`fold`, giới hạn 2 MB, lỗi file; dùng lại.
- `.../expense/ExpenseService.java` -- `today()`, `parseAmount` (đòi số dương; số dư, thưởng được phép 0 nên cần kiểm riêng).
- `.../expense/ExpenseEntryRepository.java` -- `dayTotals(from,to)` cho (ngày, loại, danh mục).
- `.../core/category/CategoryService.java` -- tên danh mục.
- `backend/src/test/java/com/thanghub/expense/BudgetForecastIntegrationTest.java` -- `MovableClock` để cố định hôm nay.
- `frontend/src/features/expense/ExpensePage.tsx` -- tabs, `ExpenseTab`; `app/navigation.ts` `covers`.
- `.../expense/components/budget/BudgetAlerts.tsx`, `Notice.tsx`, `api/budgets.ts` -- băng cảnh báo; `BudgetAlert.level`.
- `.../expense/components/report/` -- mẫu bảng cuộn ngang (`.report table`), hộp thoại chọn file.
- `frontend/src/shared/ui` -- `MoneyField`, `TextField`, `CheckField`, `Dialog`; feature không import MUI.

## Tasks & Acceptance

**Execution:**
- [x] `db/migration/V22__expense_plan.sql` -- bảng một dòng `expense_plan` (giả định), `expense_plan_due` (tên, số tiền, ngày hạn, đã trả), `expense_plan_excluded`; level cảnh báo thêm `daymax`, `dayusual`, `pace`.
- [x] `expense/PlanService.java`, `PlanController.java`, entity/repository -- `GET`/`PUT /api/v1/expense/plan`; tính theo Design Notes.
- [x] `expense/PlanWorkbookReader.java` -- `POST /api/v1/expense/plan/read` (multipart).
- [x] `expense/BudgetService.java`, `BudgetController.java` -- thêm cảnh báo kế hoạch vào tháng hiện tại, ẩn theo scope `plan:<ngày>` (ngày: hôm nay; kỳ: đầu kỳ).
- [x] `frontend/src/features/expense/` -- tab "Kế hoạch": hôm nay và kỳ này, còn tiêu đến lương, dự báo đến Tết, quỹ dự phòng, quy tắc; form giả định có "Điền từ Excel"; dùng được ở 375px.
- [x] `BudgetAlerts.tsx`, `api/budgets.ts` -- câu cho ba mức mới.
- [x] test backend (đồng hồ cố định, sổ giả bằng POI) cho matrix và công thức; test frontend cho tab, form, băng cảnh báo.
- [x] `content.ts`, `EXPERIENCE.md` -- mô tả chức năng.

**Acceptance Criteria:**
- Given đã lưu giả định, when ghi, sửa hoặc xóa một khoản, then dự báo, quỹ dự phòng và cảnh báo tính lại mà không cần tải lại trang.
- Given đã đọc từ Excel nhưng chưa lưu, when đóng form, then giả định không đổi.

## Implementation Notes

- Migration đổi sang V22: V21 đã được một commit khác (`8678ec9`, chat cho task) dùng trước khi bắt đầu làm; baseline là commit đó.
- Làm trực tiếp trong phiên chính, không dùng subagent triển khai.
- Quỹ không có chi thiết yếu (mục tiêu 0) thì không coi là "đã đạt".
- Đối chiếu bằng test tạm (đã xóa) với sổ thật, hôm nay cố định, không loại danh mục: đọc đủ mọi giả định; các kỳ lương, dịp Tết, mốc quỹ dự phòng, ngày đạt mục tiêu và các số của Cảnh báo khớp công thức. Kỳ đầu "hôm nay đến ngày lương đầu" của sổ không đưa vào app, nên dòng tổng và "tổng gom" khác sổ đúng bằng kỳ đó.

## Plan Change Log

## Review Triage Log

| # | Phát hiện | Verdict | Bằng chứng | Route |
|---|-----------|---------|------------|-------|
| 1 | Cảnh báo nhịp chi đã ẩn hiện lại khi sang tháng dương lịch | medium | `addPlanAlert` tra theo tháng hiện tại, kỳ lương vắt hai tháng | patch: tra theo scope và level; test sang tháng |
| 2 | Tiền nhà và tiết kiệm vượt lương cho trần âm, báo "Vượt" khi chưa chi | low | `max` âm so với chi 0 | patch: sàn 0; test |
| 3 | Esc đóng form làm mất thay đổi chỉ ở ô chọn | medium | `Dialog.contentOf` so `.value`, checkbox không đổi value | patch: so `checked`; test |
| 4 | Số tính ra còn phần lẻ khi giả định có phần lẻ | low | controller chỉ đặt scale 2 | patch: làm tròn đến đồng; test |
| 5 | Mục tiêu quỹ 0 vẫn ghi "Chưa đạt trong 12 kỳ" | low | `reached(null)` | patch: "–"; test |
| 6 | Ngày lương 29-31 trong file bị đổi thành 28 không báo | low | `Math.min` | patch: để người dùng gõ, liệt kê ô thiếu; test |
| 7 | `dues: [null]` gây lỗi 500 | low | `d.name()` trên null | patch: 400 `dues`; test |
| 8 | Tab trống có hai nút chính | low | DESIGN.md "đúng một nút chính" | patch: nút Excel thành nút thường |

## Design Notes

Giả định ← nhãn cột A (khớp đầu nhãn, lấy dòng đầu tiên; giá trị ở cột B):
- "Kế hoạch tiết kiệm": "Lương dự kiến" lương; "Tiền nhà" tiền nhà; "Mục tiêu tiết kiệm" % (0,x → x0); "Mức chi tiêu thực tế theo thói quen" mức chi/ngày; "Ngày nhận lương kế tiếp" → ngày lương; "Ngày ghi nhận" ngày mốc; "Tổng tiền trong tài khoản" tổng tiền; "Trong đó: tiền tiết kiệm" tiết kiệm mốc.
- "Quỹ dự phòng": "Tiền nhà / tháng", "Sinh hoạt tối thiểu", "Số tháng cần dự phòng", "Chi thiết yếu / tháng khi siết", "Thưởng tháng 13", "Chi Tết dự kiến"; các dòng sau "QUY TẮC" → ghi chú.
- "Dự báo đến Tết": dòng "Kỳ lương…" đầu tiên (cột B) → ngày bắt đầu dự báo; "Thưởng Tháng 13" thưởng Tết; "Ngân sách dự kiến chi cho Tết" chi Tết; ngày Tết đọc từ "mùng 1 = dd/mm/yyyy" ở tiêu đề.
- Khoản phải trả và danh mục loại trừ: nhập tay.

- Ngày lương P (1–28). Tiết kiệm mỗi kỳ S = lương × %.
- Dự báo: các kỳ từ kỳ bắt đầu đến trước kỳ lương cuối không sau ngày Tết (kỳ đó là "dịp Tết"). Mỗi kỳ: dự kiến = số ngày × mức chi/ngày; dư = lương − nhà − S − dự kiến; dư thực tế = lương − nhà − S − chi thực tế; chênh = dư thực tế − dư. Dịp Tết: còn dư = lương + thưởng Tết − chi Tết. Tổng gom = ΣS + Σdư + còn dư.
- Còn tiêu đến lương (tại ngày mốc): tổng tiền − tiết kiệm mốc − khoản chưa trả có hạn trước ngày lương kế (hoặc không hạn); chia số ngày đến ngày lương đó.
- Quỹ: thiết yếu = nhà + sinh hoạt; mục tiêu = thiết yếu × số tháng; tối thiểu = mức siết × số tháng. Mốc: hôm nay, rồi 12 ngày lương sau; mỗi kỳ cộng S; tại kỳ lương cuối không sau Tết cộng thưởng (cột "có thưởng") và trừ chi Tết (cả hai cột). Báo ngày đầu tiên đạt mục tiêu hoặc "chưa đạt trong 12 kỳ".
- Trần ngày = (lương − nhà − S) / số ngày kỳ. Lũy kế từ đầu kỳ đến hôm nay; dự phóng = trung bình × số ngày; vượt khi dự phóng > lương − nhà − S; cần giữ = max(0, (trần kỳ − lũy kế) / ngày còn lại). Cảnh báo: `daymax` hôm nay > trần; `dayusual` hôm nay > mức thường; `pace` dự phóng vượt.

## Verification

**Commands:**
- `cd backend && mvn test` -- expected: pass
- `cd frontend && pnpm test && pnpm build` -- expected: pass

**Manual checks:**
- Test tạm (không commit) với sổ thật, hôm nay cố định theo sổ: so các kỳ lương, mốc quỹ, trần ngày với giá trị công thức.

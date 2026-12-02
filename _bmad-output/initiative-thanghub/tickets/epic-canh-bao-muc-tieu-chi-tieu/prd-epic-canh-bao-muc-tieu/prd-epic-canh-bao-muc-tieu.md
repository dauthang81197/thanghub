---
title: "Cảnh báo và mục tiêu chi tiêu"
template: prd-epic
label: "Epic PRD"
version: 1.1.0
description: "Ngân sách tháng, mục tiêu tiết kiệm và thu nhập, cùng các cảnh báo trong app cho chi tiêu."
agents: [bmad-agent-pm]
status: final
created: 2026-12-02
updated: 2026-12-02
sources:
  - ../../epic-quan-ly-chi-tieu/epic-quan-ly-chi-tieu.md
  - ../../epic-quan-ly-chi-tieu/epic-quan-ly-chi-tieu-retrospective.md
  - ../../../prd-thanghub/prd-thanghub.md
  - ../../../arch-spine-thanghub/arch-spine-thanghub.md
  - ../../../ux-system-thanghub/EXPERIENCE.md
---

# Cảnh báo và mục tiêu chi tiêu

## Table of Contents

- [Context](#context)
- [Journeys and flows](#journeys-and-flows)
- [Requirements](#requirements)
- [Rules, edge cases and failure modes](#rules-edge-cases-and-failure-modes)
- [Instrumentation](#instrumentation)
- [Seams](#seams)
- [Changes to the parent](#changes-to-the-parent)
- [Chunky story slice map](#chunky-story-slice-map)
- [Open questions](#open-questions)

## Context

Cha: [PRD ThangHub](../../../prd-thanghub/prd-thanghub.md). Epic chi tiêu ([epic-quan-ly-chi-tieu](../../epic-quan-ly-chi-tieu/epic-quan-ly-chi-tieu.md)) đã xong: ghi thu/chi, danh mục, dashboard tháng. Chủ dự án muốn thêm cảnh báo tương lai, mục tiêu và dashboard rõ ràng; phần này đã để Parked. Epic này là phần đó.

Mục đích: từ chỗ chỉ nhìn lại chi tiêu, chủ dự án đặt được ngân sách và mục tiêu, và app báo trước khi sắp vượt.

- Moves: `dùng hằng ngày (OKR-1 → Good)`: nhắc ghi chi tiêu và dashboard có việc để xem làm tăng số ngày/tuần có ghi nhận.
- Bear hardest: `không lộ dữ liệu tài chính (INV-2)`, `một người dùng (INV-1)`.
- Counter-metric: `tải trang đầu < 3 giây`: thêm ngân sách và dự báo không được làm dashboard chậm.
- Out cho epic này: gửi email hoặc thông báo ngoài app (OQ-2 của PRD cha: email để sau); cảnh báo chạy nền khi không mở app; nhiều loại tiền tệ; chia sẻ ngân sách cho người khác; ngân sách chuyển dư sang tháng sau.

Quyết định đã chốt với chủ dự án (2026-12-02): các số 80%, 100%, ngày thứ 5, 1,5 lần và 3 tháng được duyệt; cảnh báo ẩn được; danh mục lưu trữ giữ mức ngân sách riêng; làm cả ba kiểu mục tiêu (ngân sách chi tháng, tiết kiệm, thu nhập) và cả bốn kiểu cảnh báo (sắp chạm hoặc vượt ngân sách, dự báo cuối tháng, chi bất thường, nhắc ghi chi tiêu) trong một PRD, dù mình đã đề xuất cắt nhỏ; cảnh báo chỉ hiện trong app; ngân sách là một mức cho cả tháng cộng mức riêng tùy chọn cho từng danh mục; mục tiêu tiết kiệm do chủ dự án tự ghi số đã dành; nhắc sau 2 ngày không ghi; dự báo = chi trung bình mỗi ngày × số ngày của tháng.

## Journeys and flows

### E06-UJ-1 — Thắng đặt ngân sách và được báo trước khi vượt

Thắng, vừa nhận lương, muốn giữ chi tháng này dưới 10.000.000 ₫, riêng ăn uống dưới 3.000.000 ₫.
1. Mở Chi tiêu, bấm "Đặt ngân sách" trên dashboard (E06-FR-01, E06-FR-02).
2. Nhập 10.000.000 ₫ cho cả tháng, thêm 3.000.000 ₫ cho "Ăn uống", lưu. Dashboard hiện "Đã chi 0 ₫ / 10.000.000 ₫" và thanh dùng (E06-FR-03).
3. Những ngày sau ghi khoản như thường. Khi "Ăn uống" chạm 2.400.000 ₫ (80%), băng cảnh báo vàng hiện trên dashboard: "Ăn uống đã dùng 80% ngân sách." (E06-FR-04).
4. Từ ngày 5, dashboard hiện "Dự báo cuối tháng: 11.200.000 ₫" kèm "Dự báo vượt ngân sách 1.200.000 ₫" (E06-FR-05).
5. Khi Ăn uống vượt 3.000.000 ₫, băng chuyển đỏ "Ăn uống đã vượt 150.000 ₫" và thanh danh mục đầy, chữ "Vượt".
- Khoảnh khắc giá trị: ở bước 3, Thắng biết trước khi vượt, không phải khi nhìn lại cuối tháng.
- Lỗi: nhập số tiền ≤ 0 hoặc quá lớn, báo dưới ô và không lưu.

### E06-UJ-2 — Thắng được nhắc ghi chi tiêu

Thắng quên ghi 2 ngày.
1. Mở ThangHub, thấy băng "Bạn chưa ghi khoản nào trong 2 ngày." với nút "Thêm khoản" (E06-FR-06) và chấm báo ở mục Chi tiêu (E06-FR-10).
2. Bấm, ghi bữa ăn hôm qua. Băng biến mất ngay.
- Lỗi/biên: tháng mới chưa có khoản nào thì đếm từ ngày đầu app dùng, không báo sai (xem bảng quy tắc).

### E06-UJ-3 — Thắng đặt mục tiêu tiết kiệm và theo dõi

1. Vào tab "Mục tiêu", bấm "Mục tiêu mới": tên "Quỹ du lịch", 20.000.000 ₫, hạn 30/06/2027 (E06-FR-08).
2. Cuối tháng, bấm "Thêm tiền đã dành", nhập 3.000.000 ₫. Thẻ mục tiêu hiện "3.000.000 ₫ / 20.000.000 ₫ · 15% · còn thiếu 17.000.000 ₫" (E06-FR-08).
3. Đặt mục tiêu thu nhập tháng 15.000.000 ₫ (E06-FR-09); dashboard hiện "Thu 12.000.000 ₫ / 15.000.000 ₫ (80%)".
- Khoảnh khắc giá trị: nhìn một con số còn thiếu cho từng mục tiêu.

### E06-UJ-4 — Thắng thấy chi bất thường

Sau 3 tháng có dữ liệu, tháng này "Đi lại" đã chi gấp đôi mức thường. Dashboard hiện "Đi lại cao bất thường: 1.200.000 ₫, thường khoảng 500.000 ₫" (E06-FR-07). Nếu chưa đủ 3 tháng dữ liệu, không hiện gì.

## Requirements

**Ngân sách**
- **E06-FR-01 — Ngân sách tháng:** Chủ dự án đặt một mức ngân sách chi cho cả tháng (số tiền lớn hơn 0, VND); mức áp từ tháng đang đặt trở đi cho đến khi đổi, tháng trước giữ mức cũ. Kết quả: dashboard hiện mức đã đặt.
- **E06-FR-02 — Ngân sách danh mục:** Chủ dự án đặt, đổi hoặc bỏ mức riêng cho từng danh mục chưa lưu trữ. Kết quả: danh mục có mức riêng được theo dõi riêng; không có thì không giới hạn riêng.
- **E06-FR-03 — Mức dùng ngân sách:** Dashboard hiện, cho ngân sách tháng và từng danh mục có mức, số đã chi, mức ngân sách, phần trăm, số còn lại và thanh dùng; khi vượt hiện chữ "Vượt {số tiền}" và màu chi, không chỉ màu.

**Cảnh báo**
- **E06-FR-04 — Cảnh báo ngưỡng:** Khi chi của tháng hoặc của một danh mục có mức đạt 80% và 100% mức ngân sách, dashboard hiện băng cảnh báo đúng mức (80% là "sắp chạm", 100% là "vượt"). Băng tính từ dữ liệu hiện có và hết khi dữ liệu không còn thỏa (sửa, xóa khoản, đổi ngân sách, qua tháng).
- **E06-FR-05 — Dự báo cuối tháng:** Từ ngày thứ 5 của tháng đang xem là tháng hiện tại, dashboard hiện dự báo = chi trung bình mỗi ngày (tổng chi chia số ngày đã qua) × số ngày của tháng; khi dự báo vượt ngân sách tháng, hiện cảnh báo "Dự báo vượt ngân sách {số tiền}".
- **E06-FR-06 — Nhắc ghi chi tiêu:** Khi sau 2 ngày liền (theo ngày Việt Nam) không có khoản nào được ghi, mở Chi tiêu hiện băng nhắc kèm nút "Thêm khoản"; ghi một khoản thì băng biến mất.
- **E06-FR-07 — Chi bất thường:** Khi tổng chi của một danh mục trong tháng hiện tại vượt 1,5 lần mức trung bình tháng của 3 tháng liền trước và các tháng đó đều có chi cho danh mục đó, dashboard hiện cảnh báo nêu số hiện tại và mức thường; không đủ dữ liệu thì không hiện.
- **E06-FR-12 — Ẩn cảnh báo:** Chủ dự án ẩn một cảnh báo đang hiện; cảnh báo đó không hiện lại cho đến khi mức của nó đổi (ví dụ từ 80% lên 100%) hoặc sang tháng mới. Ẩn không xóa dữ liệu và không đổi mức dùng ngân sách trên dashboard.
- **E06-FR-10 — Chỉ báo cảnh báo:** Khi có ít nhất một cảnh báo đang hiện (chưa bị ẩn), mục Chi tiêu trên điều hướng có chấm báo (kèm chữ cho trình đọc màn hình).

**Mục tiêu**
- **E06-FR-08 — Mục tiêu tiết kiệm:** Chủ dự án tạo, sửa, xóa mục tiêu tiết kiệm (tên, số tiền mục tiêu lớn hơn 0, hạn tùy chọn) và thêm, sửa, xóa từng khoản tiền đã dành; mỗi mục tiêu hiện tổng đã dành, phần trăm, số còn thiếu và trạng thái "Hoàn thành" khi đã dành đủ.
- **E06-FR-09 — Mục tiêu thu nhập:** Chủ dự án đặt một mức thu mong muốn cho tháng; dashboard hiện tổng thu / mức và phần trăm của tháng đang xem.

**Chung**
- **E06-FR-11 — Giao diện và trạng thái:** Các màn mới theo `DESIGN.md`/`EXPERIENCE.md` và đủ trạng thái trống, tải, lỗi, lỗi theo trường; tiền luôn dạng `1.250.000 ₫`.

Chủ dự án đã duyệt các số 80%, 100%, ngày thứ 5, 1,5 lần và 3 tháng (2026-12-02); việc ẩn cảnh báo và giữ mức ngân sách của danh mục lưu trữ là quyết định của chủ dự án.

## Rules, edge cases and failure modes

| Trường hợp | Sản phẩm làm gì |
|---|---|
| Chưa đặt ngân sách | Dashboard không hiện mức dùng, chỉ có lời mời "Đặt ngân sách"; không cảnh báo ngưỡng và dự báo vượt |
| Ngân sách ≤ 0, không phải số, quá 12 chữ số nguyên, hơn 2 chữ số thập phân | Từ chối, báo đúng trường (cùng quy tắc tiền ở story 2.1) |
| Ngân sách danh mục lớn hơn ngân sách tháng | Cho phép (mức riêng và mức tổng độc lập); không báo lỗi |
| Danh mục có ngân sách bị lưu trữ | Giữ mức riêng, vẫn hiện mức dùng (ở cuối, kèm huy hiệu "Đã lưu trữ"), vẫn có cảnh báo ngưỡng nhưng ẩn được; bỏ lưu trữ thì dùng lại mức đó |
| Chi đúng bằng 80% hoặc 100% | Tính là đạt ngưỡng (≥) |
| Sửa hoặc xóa khoản làm chi giảm dưới ngưỡng | Cảnh báo biến mất vì tính lại từ dữ liệu |
| Xem tháng khác tháng hiện tại | Ngân sách và mức dùng của tháng đó hiện; dự báo và cảnh báo ngưỡng chỉ cho tháng hiện tại; nhắc ghi không hiện |
| Tháng chỉ mới vài ngày (trước ngày 5) | Không hiện dự báo |
| Chưa từng ghi khoản nào | Không nhắc ghi chi tiêu (không có mốc để đếm) |
| Chi bất thường khi chưa đủ 3 tháng có chi cho danh mục | Không hiện cảnh báo, không báo lỗi |
| Mục tiêu tiết kiệm đã dành vượt mục tiêu | Hiện "Hoàn thành", phần trăm hiện số thật (có thể > 100%) |
| Số đã dành thêm ≤ 0 | Từ chối, báo đúng trường |
| Xóa mục tiêu có khoản đã dành | Hỏi xác nhận, xóa cả các khoản đã dành, không khôi phục |
| API lỗi hoặc mất kết nối khi đặt ngân sách | Báo lỗi dưới ô, giữ số đã nhập; không hiện trạng thái giả |
| Ẩn một cảnh báo rồi mức đổi (80% lên 100%) hoặc sang tháng mới | Cảnh báo hiện lại |
| Hai tab cùng sửa ngân sách | Lần lưu sau thắng; tab kia nạp lại khi mở `[ASSUMPTION]` |
| Chưa đăng nhập | 401 theo RFC 9457 (INV-2) |

## Instrumentation

| Cần chứng minh | Đo bằng | Đọc ở đâu, ai đọc |
|---|---|---|
| OKR-1 (dùng hằng ngày → Good: ≥ 5 ngày/tuần) | Số ngày/tuần có khoản mới, đếm từ `created_at` đã có ở epic chi tiêu | Truy vấn hằng tháng, chủ dự án |
| Cảnh báo có ích | Cảnh báo ngưỡng hiện trước khi chi vượt: so thời điểm cảnh báo 80% với ngày chi vượt 100% trong cùng tháng, tính được từ dữ liệu khoản | Truy vấn cuối tháng, chủ dự án |
| Nhắc ghi chi tiêu có tác dụng | Số ngày có ghi nhận trước và sau khi có tính năng, trong cùng truy vấn OKR-1 | Cùng truy vấn |
| Counter-metric tải trang < 3 giây | Test hiệu năng dashboard với 2.000 khoản kèm ngân sách và dự báo | Test tự động |

Không thêm sự kiện hay log riêng. `[ASSUMPTION: chủ dự án dùng truy vấn tay như đã làm cho OKR-1.]`

## Seams

| Bên kia | Epic này cần hoặc cho | Chủ | Khi không dùng được |
|---|---|---|---|
| Epic chi tiêu (đã xong) | Tổng thu, chi theo tháng và theo danh mục, danh sách khoản, `created_at` | epic-quan-ly-chi-tieu | Dashboard hiện lỗi tải; không hiện cảnh báo giả |
| Danh mục ở `core` | Ngân sách danh mục tham chiếu danh mục; danh mục lưu trữ bỏ mức riêng | core | Xem bảng quy tắc |
| E05 Lịch nhắc việc (chưa làm) | Không dùng chung ở epic này: nhắc ghi chi tiêu và cảnh báo tính khi mở app, không có tiến trình nền | E05 | Khi E05 có hệ thống nhắc, có thể chuyển nhắc ghi chi tiêu sang đó (OQ-2 của PRD cha) |

## Changes to the parent

Đã áp 2026-12-02 (Sofia, theo yêu cầu của chủ dự án):
- [PRD cha](../../../prd-thanghub/prd-thanghub.md): thêm **E06 — Cảnh báo và mục tiêu chi tiêu** vào Epic Map (sau E02, moves OKR-1) và noun "Ngân sách và mục tiêu".
- Initiative: thêm R6 (E06) và epic id 6 trong `tickets.toml`.
- Epic chi tiêu: ghi Decision chuyển phần Parked sang epic này.
- Không đổi invariant hay OKR; không ảnh hưởng quyết định kiến trúc (AD-n) vì cảnh báo tính khi mở app, không cần job nền. Cần Winston xem lại nếu về sau muốn cảnh báo chạy nền.

## Chunky story slice map

| Story | Kết quả | Hành trình |
|---|---|---|
| S1 — Ngân sách tháng và cảnh báo ngưỡng | Đặt ngân sách tổng và theo danh mục; dashboard hiện mức dùng; băng cảnh báo sắp chạm/vượt và chấm báo | E06-UJ-1 (bước 1–3, 5) |
| S2 — Dự báo và nhắc ghi chi tiêu | Dự báo cuối tháng với cảnh báo vượt dự kiến; nhắc sau 2 ngày không ghi | E06-UJ-1 (bước 4), E06-UJ-2 |
| S3 — Mục tiêu tiết kiệm và thu nhập | Tạo, theo dõi, hoàn thành mục tiêu tiết kiệm; mục tiêu thu nhập trên dashboard | E06-UJ-3 |
| S4 — Chi bất thường | Cảnh báo danh mục cao bất thường khi đủ 3 tháng dữ liệu | E06-UJ-4 |

**100% FR Coverage Matrix**

| Yêu cầu | Story |
|---|---|
| E06-FR-01, E06-FR-02, E06-FR-03 | S1 |
| E06-FR-04, E06-FR-10, E06-FR-12 | S1 |
| E06-FR-05, E06-FR-06 | S2 |
| E06-FR-08, E06-FR-09 | S3 |
| E06-FR-07 | S4 |
| E06-FR-11 (giao diện và trạng thái) | S1–S4, mỗi story cho phần của mình |
| Instrumentation: OKR-1 (truy vấn), cảnh báo có ích, nhắc có tác dụng | S1 và S2 (dữ liệu có sẵn, không code thêm) |
| Instrumentation: tải trang < 3 giây | S1 (test hiệu năng), kiểm lại ở S2 |

S1 là story rủi ro nhất (lưu trữ ngân sách, quy tắc ngưỡng) nên làm trước. S4 để cuối vì chỉ có ý nghĩa khi đã có dữ liệu nhiều tháng.

## Open questions

- Đã giải quyết 2026-12-02: ẩn cảnh báo (có, E06-FR-12); ngưỡng và số mặc định (duyệt); ngân sách danh mục lưu trữ (giữ).
- **E06-OQ-1 — Có muốn chuyển dư ngân sách sang tháng sau không?** Đang để ngoài phạm vi. Người quyết: chủ dự án. Không chặn.
- **E06-OQ-2 — Kênh email** để PRD cha (OQ-2), thuộc epic E05. Không chặn epic này.
- Epic E05 (nhắc lịch): nếu có hệ thống nhắc nền, nên dùng chung cho nhắc ghi chi tiêu.

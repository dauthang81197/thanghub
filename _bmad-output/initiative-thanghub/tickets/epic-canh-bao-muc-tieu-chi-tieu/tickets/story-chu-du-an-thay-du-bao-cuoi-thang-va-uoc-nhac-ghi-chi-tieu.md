---
id: 2
type: story
title: "Chủ dự án thấy dự báo cuối tháng và được nhắc ghi chi tiêu"
parent: epic-canh-bao-muc-tieu-chi-tieu
covers: [R3, R6, R7]
after: [1]
refined: true
hitl: false
risk: low
---

# Chủ dự án thấy dự báo cuối tháng và được nhắc ghi chi tiêu

## Description

Dashboard hiện dự báo chi cuối tháng và cảnh báo vượt dự kiến; mở app sau 2 ngày không ghi thì có nhắc.

## Requirements

1. **Dự báo cuối tháng** (R3 / E06-FR-05)
   **Given** tháng hiện tại ngày thứ 10, đã chi 3.000.000 ₫, tháng 31 ngày
   **When** xem dashboard
   **Then** dự báo = 3.000.000 chia 10 nhân 31 = 9.300.000 ₫ hiện cạnh ngân sách
   **And** tính bằng số thập phân chính xác, làm tròn đến đồng

2. **Dự báo vượt ngân sách** (R3 / E06-FR-05)
   **Given** ngân sách tháng 9.000.000 ₫ và dự báo 9.300.000 ₫
   **When** xem dashboard
   **Then** hiện "Dự báo vượt ngân sách 300.000 ₫"
   **And** dự báo bằng đúng ngân sách thì không cảnh báo

3. **Chưa đủ ngày để dự báo** (R3 / E06-FR-05)
   **Given** đang ở ngày 1 đến 4 của tháng, hoặc xem tháng khác tháng hiện tại
   **When** xem dashboard
   **Then** không hiện dự báo
   **And** chưa đặt ngân sách thì chỉ hiện dự báo, không cảnh báo vượt

4. **Nhắc ghi chi tiêu** (R3 / E06-FR-06)
   **Given** đã có khoản trước đó, nhưng 2 ngày liền (giờ Việt Nam) không ghi khoản nào
   **When** mở Chi tiêu
   **Then** băng "Bạn chưa ghi khoản nào trong 2 ngày." kèm nút "Thêm khoản"
   **And** nút mở hộp ghi khoản

5. **Hết nhắc khi ghi** (R3 / E06-FR-06)
   **Given** băng nhắc đang hiện
   **When** ghi một khoản
   **Then** băng biến mất ngay

6. **Không nhắc khi chưa có mốc** (R3 / E06-FR-06)
   **Given** chưa từng ghi khoản nào
   **When** mở Chi tiêu
   **Then** không hiện nhắc
   **And** xem tháng khác tháng hiện tại cũng không nhắc

7. **Giao diện và trạng thái** (R6 / E06-FR-11)
   **Given** dự báo và nhắc
   **When** tải, lỗi
   **Then** đủ trạng thái; không số giả khi lỗi tải

8. **Hiệu năng** (R7 / counter-metric)
   **Given** 2.000 khoản
   **When** mở dashboard có dự báo
   **Then** tải dưới 3 giây

## Boundaries

- Không có: cảnh báo ngưỡng (story 1), mục tiêu (story 3), chi bất thường (story 4), email, job nền.
- Must not change: tổng của dashboard và ngưỡng của story 1.

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-canh-bao-muc-tieu-chi-tieu/epic-canh-bao-muc-tieu-chi-tieu.md, Requirements R3, R6, R7, Constraints C1-C5
- prd — _bmad-output/initiative-thanghub/tickets/epic-canh-bao-muc-tieu-chi-tieu/prd-epic-canh-bao-muc-tieu/prd-epic-canh-bao-muc-tieu.md (E06-FR-05, 06, 11)
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md; EXPERIENCE.md#component-patterns, #state-patterns
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md (AD-1, AD-3, quy ước tiền, thời gian, lỗi API)

## Notes

- Decision: 2026-12-02 các số 80%, 100%, ngày thứ 5, 1,5 lần và 3 tháng do chủ dự án duyệt; xem E06-OQ trong prd-epic.

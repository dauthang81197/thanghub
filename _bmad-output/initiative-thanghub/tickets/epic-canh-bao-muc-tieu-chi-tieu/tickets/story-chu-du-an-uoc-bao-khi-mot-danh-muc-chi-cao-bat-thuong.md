---
id: 4
type: story
title: "Chủ dự án được báo khi một danh mục chi cao bất thường"
parent: epic-canh-bao-muc-tieu-chi-tieu
covers: [R5, R6]
after: [1]
refined: true
hitl: false
risk: low
---

# Chủ dự án được báo khi một danh mục chi cao bất thường

## Description

Dashboard cảnh báo danh mục có chi tháng này cao bất thường so với 3 tháng trước, chỉ khi đủ dữ liệu.

## Requirements

1. **Cảnh báo chi bất thường** (R5 / E06-FR-07)
   **Given** 3 tháng liền trước đều có chi "Đi lại" trung bình 500.000 ₫/tháng và tháng này 1.200.000 ₫
   **When** xem dashboard tháng hiện tại
   **Then** hiện "Đi lại cao bất thường: 1.200.000 ₫, thường khoảng 500.000 ₫"
   **And** ngưỡng là hơn 1,5 lần mức trung bình; đúng 1,5 lần thì không báo

2. **Chưa đủ dữ liệu** (R5 / E06-FR-07)
   **Given** danh mục có ít hơn 3 tháng liền trước có chi
   **When** xem dashboard
   **Then** không hiện cảnh báo, không lỗi
   **And** tháng trước đó không có chi cho danh mục tính là thiếu dữ liệu

3. **Chỉ tháng hiện tại** (R5 / E06-FR-07)
   **Given** xem tháng cũ
   **When** xem dashboard
   **Then** không hiện cảnh báo chi bất thường

4. **Ẩn cảnh báo** (R5 / E06-FR-12)
   **Given** cảnh báo chi bất thường đang hiện
   **When** ẩn
   **Then** biến mất cho tới khi mức đổi hoặc sang tháng mới
   **And** dùng chung cơ chế ẩn của story 1

5. **Tính trong cơ sở dữ liệu** (R5 / C1)
   **Given** chi theo tháng và danh mục
   **When** tính trung bình
   **Then** cộng và trung bình bằng `numeric` trong SQL, không dùng số thực

6. **Giao diện và trạng thái** (R6 / E06-FR-11)
   **Given** cảnh báo
   **When** tải, lỗi
   **Then** đủ trạng thái, có chữ không chỉ màu

7. **Hiệu năng** (R7 / counter-metric)
   **Given** 2.000 khoản nhiều tháng
   **When** mở dashboard
   **Then** tải dưới 3 giây

## Boundaries

- Không có: học máy hay thống kê phức tạp, so với cùng kỳ năm trước, chi bất thường theo từng khoản, email, job nền.
- Must not change: cách tính tổng của dashboard.

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-canh-bao-muc-tieu-chi-tieu/epic-canh-bao-muc-tieu-chi-tieu.md, Requirements R5, R6, Constraints C1-C5
- prd — _bmad-output/initiative-thanghub/tickets/epic-canh-bao-muc-tieu-chi-tieu/prd-epic-canh-bao-muc-tieu/prd-epic-canh-bao-muc-tieu.md (E06-FR-07, 11)
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md; EXPERIENCE.md#component-patterns, #state-patterns
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md (AD-1, AD-3, quy ước tiền, thời gian, lỗi API)

## Notes

- Decision: 2026-12-02 các số 80%, 100%, ngày thứ 5, 1,5 lần và 3 tháng do chủ dự án duyệt; xem E06-OQ trong prd-epic.

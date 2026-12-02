---
id: 3
type: story
title: "Chủ dự án đặt mục tiêu tiết kiệm và thu nhập và theo dõi tiến độ"
parent: epic-canh-bao-muc-tieu-chi-tieu
covers: [R4, R6]
after: [1]
refined: true
hitl: false
risk: low
---

# Chủ dự án đặt mục tiêu tiết kiệm và thu nhập và theo dõi tiến độ

## Description

Chủ dự án tạo mục tiêu tiết kiệm, tự ghi số đã dành và thấy tiến độ; đặt mục tiêu thu nhập tháng và thấy tiến độ trên dashboard.

## Requirements

1. **Tạo mục tiêu tiết kiệm** (R4 / E06-FR-08)
   **Given** tab "Mục tiêu"
   **When** tạo "Quỹ du lịch", 20.000.000 ₫, hạn 30/06/2027 (hạn tùy chọn)
   **Then** mục tiêu hiện trong danh sách, còn sau tải lại
   **And** tên trống, số tiền ≤ 0 hoặc sai định dạng bị từ chối, 400 có `field`

2. **Thêm tiền đã dành** (R4 / E06-FR-08)
   **Given** mục tiêu 20.000.000 ₫
   **When** thêm 3.000.000 ₫ đã dành
   **Then** hiện "3.000.000 ₫ / 20.000.000 ₫ · 15% · còn thiếu 17.000.000 ₫"
   **And** số đã dành ≤ 0 bị từ chối, báo đúng trường

3. **Sửa và xóa khoản đã dành** (R4 / E06-FR-08)
   **Given** một khoản đã dành
   **When** sửa số tiền hoặc xóa
   **Then** tổng đã dành, phần trăm và số còn thiếu cập nhật đúng
   **And** khoản không còn thì 404, giao diện báo và nạp lại

4. **Hoàn thành mục tiêu** (R4 / E06-FR-08)
   **Given** tổng đã dành đạt hoặc vượt mục tiêu
   **When** xem mục tiêu
   **Then** hiện "Hoàn thành"; phần trăm hiện số thật (có thể trên 100%)

5. **Sửa và xóa mục tiêu** (R4 / E06-FR-08)
   **Given** mục tiêu có khoản đã dành
   **When** sửa tên, số tiền, hạn; hoặc xóa
   **Then** sửa cập nhật tiến độ; xóa có bước xác nhận và xóa cả các khoản đã dành, không khôi phục
   **And** hủy xác nhận thì giữ nguyên

6. **Mục tiêu thu nhập tháng** (R4 / E06-FR-09)
   **Given** mức thu mong muốn 15.000.000 ₫ và tổng thu 12.000.000 ₫
   **When** xem dashboard
   **Then** hiện "Thu 12.000.000 ₫ / 15.000.000 ₫ (80%)"
   **And** chưa đặt mức thì chỉ có lời mời đặt; mức hợp lệ theo quy tắc tiền

7. **Tiền chính xác** (R4 / C1)
   **Given** số lẻ 0,10 và 0,20 đã dành
   **When** xem tổng
   **Then** 0,30 đúng, không sai số thực

8. **Giao diện và trạng thái** (R6 / E06-FR-11)
   **Given** tab Mục tiêu
   **When** trống, tải, lỗi
   **Then** trống: "Chưa có mục tiêu nào" cùng nút tạo; có trạng thái tải và lỗi; thu và chi không nhầm màu

9. **API cần xác thực** (R6 / C3)
   **Given** chưa đăng nhập
   **When** gọi API mục tiêu
   **Then** 401 Problem Details

## Boundaries

- Không có: tự tính tiến độ từ thu trừ chi, nhiều loại tiền, chia sẻ mục tiêu, cảnh báo khi trễ hạn (chưa trong phạm vi), email.
- Must not change: tổng của dashboard; tiền đã dành là dữ liệu riêng, không phải khoản thu/chi.

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-canh-bao-muc-tieu-chi-tieu/epic-canh-bao-muc-tieu-chi-tieu.md, Requirements R4, R6, Constraints C1-C5
- prd — _bmad-output/initiative-thanghub/tickets/epic-canh-bao-muc-tieu-chi-tieu/prd-epic-canh-bao-muc-tieu/prd-epic-canh-bao-muc-tieu.md (E06-FR-08, 09, 11)
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md; EXPERIENCE.md#component-patterns, #state-patterns
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md (AD-1, AD-3, quy ước tiền, thời gian, lỗi API)

## Notes

- Decision: 2026-12-02 các số 80%, 100%, ngày thứ 5, 1,5 lần và 3 tháng do chủ dự án duyệt; xem E06-OQ trong prd-epic.

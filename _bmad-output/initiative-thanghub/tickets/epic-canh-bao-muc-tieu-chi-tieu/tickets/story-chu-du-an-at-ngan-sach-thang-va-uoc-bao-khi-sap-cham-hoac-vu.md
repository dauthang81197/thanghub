---
id: 1
type: story
title: "Chủ dự án đặt ngân sách tháng và được báo khi sắp chạm hoặc vượt"
parent: epic-canh-bao-muc-tieu-chi-tieu
covers: [R1, R2, R6, R7]
after: ['2.4']
refined: true
hitl: false
risk: medium
---

# Chủ dự án đặt ngân sách tháng và được báo khi sắp chạm hoặc vượt

## Description

Chủ dự án đặt ngân sách chi cho cả tháng và cho từng danh mục, thấy mức dùng trên dashboard và được báo khi sắp chạm (80%) hoặc vượt (100%). Là nền cho các story sau của epic.

## Requirements

1. **Đặt ngân sách tháng** (R1 / E06-FR-01)
   **Given** chưa có ngân sách
   **When** đặt 10.000.000 ₫ cho tháng hiện tại
   **Then** dashboard hiện "Đã chi X / 10.000.000 ₫", phần trăm, số còn lại và thanh dùng
   **And** tháng trước (nếu đã có) giữ mức cũ; mức mới áp từ tháng đang đặt trở đi

2. **Đặt, đổi, bỏ ngân sách danh mục** (R1 / E06-FR-02)
   **Given** danh mục chưa lưu trữ
   **When** đặt 3.000.000 ₫ cho "Ăn uống", rồi đổi hoặc bỏ
   **Then** danh mục có mức riêng được theo dõi riêng; bỏ thì không giới hạn riêng
   **And** danh mục lưu trữ giữ mức và hiện cuối danh sách với huy hiệu "Đã lưu trữ"; bỏ lưu trữ thì dùng lại mức đó

3. **Ngân sách sai bị từ chối** (R1 / E06-FR-01, 02)
   **Given** ô ngân sách
   **When** gửi số ≤ 0, không phải số, quá 12 chữ số nguyên hoặc hơn 2 thập phân
   **Then** không lưu, API trả 400 Problem Details có `field`, giao diện báo dưới ô và giữ số đã nhập
   **And** ngân sách danh mục lớn hơn ngân sách tháng vẫn được phép

4. **Hiện mức dùng và vượt** (R1 / E06-FR-03)
   **Given** ngân sách tháng 10.000.000 ₫ và chi 10.150.000 ₫
   **When** xem dashboard
   **Then** hiện "Vượt 150.000 ₫" bằng chữ, màu chi và thanh đầy; không chỉ màu
   **And** tháng chưa đặt ngân sách chỉ hiện lời mời "Đặt ngân sách", không cảnh báo

5. **Cảnh báo sắp chạm và vượt** (R2 / E06-FR-04)
   **Given** ngân sách danh mục "Ăn uống" 3.000.000 ₫
   **When** chi đạt 2.400.000 ₫ (80%) rồi 3.000.000 ₫ (100%)
   **Then** băng "sắp chạm" rồi băng "vượt" hiện trên dashboard; chi đúng bằng ngưỡng cũng tính (≥)
   **And** sửa hoặc xóa khoản làm chi giảm dưới ngưỡng thì băng biến mất; cảnh báo chỉ cho tháng hiện tại

6. **Ẩn cảnh báo** (R2 / E06-FR-12)
   **Given** một cảnh báo "sắp chạm" đang hiện
   **When** chủ dự án ẩn nó
   **Then** băng biến mất, mức dùng ngân sách trên dashboard không đổi
   **And** hiện lại khi mức lên 100% hoặc sang tháng mới

7. **Chỉ báo ở điều hướng** (R2 / E06-FR-10)
   **Given** có cảnh báo chưa ẩn
   **When** xem thanh điều hướng
   **Then** mục Chi tiêu có chấm báo kèm chữ cho trình đọc màn hình; hết cảnh báo thì hết chấm

8. **Giao diện và trạng thái** (R6 / E06-FR-11)
   **Given** màn đặt ngân sách
   **When** tải, lỗi, trống, mạng lỗi
   **Then** đủ trạng thái trống, tải, lỗi theo trường như `EXPERIENCE.md`; tiền dạng `1.250.000 ₫`
   **And** API lỗi: báo dưới ô, không hiện trạng thái giả

9. **API cần xác thực** (R6 / C3)
   **Given** chưa đăng nhập
   **When** gọi API ngân sách
   **Then** 401 Problem Details

10. **Hiệu năng** (R7 / counter-metric)
   **Given** 2.000 khoản kèm ngân sách tháng và danh mục
   **When** mở dashboard
   **Then** tải dưới 3 giây
   **And** dữ liệu OKR-1 vẫn đọc được từ `created_at`

## Boundaries

- Không có: dự báo cuối tháng, nhắc ghi chi tiêu (story 2), mục tiêu tiết kiệm và thu nhập (story 3), chi bất thường (story 4), email, job nền, chuyển dư sang tháng sau.
- Must not change: cách tính tổng của dashboard và các API khoản/danh mục hiện có; chỉ thêm.

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-canh-bao-muc-tieu-chi-tieu/epic-canh-bao-muc-tieu-chi-tieu.md, Requirements R1, R2, R6, R7, Constraints C1-C5
- prd — _bmad-output/initiative-thanghub/tickets/epic-canh-bao-muc-tieu-chi-tieu/prd-epic-canh-bao-muc-tieu/prd-epic-canh-bao-muc-tieu.md (E06-FR-01..04, 10, 11, 12)
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md; EXPERIENCE.md#component-patterns, #state-patterns
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md (AD-1, AD-3, quy ước tiền, thời gian, lỗi API)

## Notes

- Decision: 2026-12-02 các số 80%, 100%, ngày thứ 5, 1,5 lần và 3 tháng do chủ dự án duyệt; xem E06-OQ trong prd-epic.

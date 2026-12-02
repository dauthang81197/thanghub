---
id: 4
type: story
title: "Chủ dự án dùng giao diện chi tiêu đã thiết kế gọn, sáng tối, dùng được trên điện thoại"
parent: epic-quan-ly-chi-tieu
covers: [R1, R2, R3, R4]
after: [3]
refined: true
hitl: false
risk: low
---

# Chủ dự án dùng giao diện chi tiêu đã thiết kế gọn, sáng tối, dùng được trên điện thoại

## Description

Giao diện hiện là HTML thô. Story này áp hệ thống thiết kế vào đúng các màn đã có; không thêm chức năng và không đổi backend.

## Requirements

1. **Token và chế độ sáng tối** (R4)
   **Given** `DESIGN.md`
   **When** mở app
   **Then** màu, chữ, bo góc, khoảng cách lấy từ biến CSS khớp `DESIGN.md#colors`, `#typography`, `#shapes`
   **And** nền sáng hoặc tối theo cài đặt hệ thống, không phụ thuộc thư viện giao diện

2. **Khung điều hướng** (R4)
   **Given** đã đăng nhập, màn từ 720px
   **When** mở Chi tiêu
   **Then** có thanh bên rộng 232px với logo, mục Chi tiêu đang chọn, Task/Sách/Lịch xám "Sắp có" không bấm được, email và Đăng xuất ở cuối
   **And** dưới 720px thanh bên thành thanh tab dưới (Chi tiêu, Danh mục, Tài khoản) và nút thêm khoản nổi 56px

3. **Dashboard tháng** (R4)
   **Given** tháng có khoản
   **When** xem Tổng quan
   **Then** thanh chọn tháng, ba thẻ Tổng thu, Tổng chi, Chênh lệch (dấu và màu theo `EXPERIENCE.md#component-patterns`), khối "Chi theo danh mục" và "Thu theo danh mục" có phần trăm và thanh tỷ lệ, danh sách khoản
   **And** số tiền dạng `1.250.000 ₫`, chữ số đều chiều rộng, căn phải; thu và chi luôn có nhãn chữ và dấu, không chỉ màu

4. **Hộp thoại ghi và sửa khoản** (R1, R2)
   **Given** bấm "Thêm khoản" hoặc Sửa
   **When** hộp mở
   **Then** là hộp thoại (ngăn kéo dưới ở điện thoại), trường theo thứ tự Loại, Số tiền (focus sẵn), Danh mục, Ngày, Ghi chú; Esc đóng, Enter gửi, focus giữ trong hộp và trả về nút mở khi đóng
   **And** lỗi hiện dưới đúng trường kèm vùng thông báo, dữ liệu đã nhập được giữ; lưu thành công thì đóng hộp và hiện thông báo ngắn

5. **Sửa, xóa tại dòng khoản** (R2)
   **Given** danh sách khoản
   **When** hover hoặc focus (máy tính) hoặc ở điện thoại
   **Then** Sửa và Xóa hiện ra và dùng được bằng bàn phím; xóa có bước xác nhận "Xóa khoản này? Không khôi phục được." với Hủy; không dùng `alert` hay `confirm` của trình duyệt

6. **Quản lý danh mục** (R3)
   **Given** tab Danh mục
   **When** tạo, đổi tên, lưu trữ, bỏ lưu trữ
   **Then** dùng cùng thành phần (ô nhập, nút, huy hiệu "Đã lưu trữ"), danh mục lưu trữ nằm cuối với chữ phụ

7. **Trạng thái** (R4)
   **Given** tháng chưa có khoản, đang tải, hoặc lỗi tải
   **When** xem dashboard
   **Then** tháng trống hiện "Chưa có khoản nào trong tháng này." cùng nút thêm; đang tải hiện khung xương; lỗi hiện băng "Không tải được dữ liệu." với nút "Thử lại" và giữ số cũ mờ

8. **Màn đăng nhập** (R4)
   **Given** chưa có phiên
   **When** mở app
   **Then** màn đăng nhập theo cùng token với nút chính "Đăng nhập bằng Google"; bị từ chối hiện "Tài khoản này không được phép truy cập."

9. **Không hỏng chức năng cũ** (R1–R4)
   **Given** 22 test frontend hiện có
   **When** chạy `pnpm test` và `pnpm build`
   **Then** xanh; test được cập nhật chỉ khi cấu trúc DOM đổi có chủ ý, mỗi hành vi cũ vẫn có test

10. **Dễ đọc cơ bản** (R4)
    **Given** giao diện
    **When** kiểm tra bằng bàn phím và trên điện thoại
    **Then** mọi phần tử tương tác có vòng focus, ô nhập có nhãn thấy được, mục chạm điện thoại cao tối thiểu 44px, không tràn ngang ở 390px, tôn trọng `prefers-reduced-motion`

## Boundaries

- Không có: đổi backend hoặc API, thư viện giao diện hay CSS-in-JS, biểu đồ, cảnh báo, mục tiêu, các module Task/Sách/Lịch (chỉ chỗ giữ "Sắp có"), phím tắt ngoài `n`, mũi tên và Esc.
- Must not change: hành vi nghiệp vụ và chuỗi tiền của story 2.1–2.3.
- Thiếu mockup cho tab Danh mục, đăng nhập: theo `EXPERIENCE.md` và token, tự bố cục.

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-quan-ly-chi-tieu/epic-quan-ly-chi-tieu.md, Requirements R1–R4
- design — _bmad-output/initiative-thanghub/ux-system-thanghub/DESIGN.md
- experience — _bmad-output/initiative-thanghub/ux-system-thanghub/EXPERIENCE.md#information-architecture, #component-patterns, #state-patterns, #interaction-primitives, #accessibility-floor
- mockup — _bmad-output/initiative-thanghub/ux-system-thanghub/mockups/key-dashboard.html (hai tài liệu trên thắng khi mâu thuẫn)

## Notes

- Decision: không dùng thư viện giao diện, CSS thuần theo `DESIGN.md` (2026-12-02).
- Assumption: hộp thoại dùng thẻ `<dialog>` hoặc tương đương tự viết, người build chọn.

---
id: 1
type: story
title: "Chủ dự án đăng nhập Google và thấy trang chủ trên máy local"
parent: epic-nen-tang-sso-cicd
covers: [R1]
after: []
refined: true
hitl: true
risk: medium
---

# Chủ dự án đăng nhập Google và thấy trang chủ trên máy local

## Description

Dựng khung monorepo chạy bằng docker compose; chủ dự án đăng nhập Google, email lạ bị từ chối, API cần xác thực. Người cần tạo OAuth client trong Google Cloud.

## Requirements

1. **Đăng nhập thành công** (R1)
   **Given** `docker compose up` đã chạy và `ALLOWED_EMAIL` là email Google của chủ dự án
   **When** chủ dự án bấm đăng nhập và xác thực bằng Google
   **Then** trang chủ hiện ra với tên hoặc email của họ
   **And** làm mới trang vẫn còn đăng nhập

2. **Email lạ bị từ chối** (R1)
   **Given** một tài khoản Google không phải `ALLOWED_EMAIL`
   **When** tài khoản đó hoàn tất đăng nhập Google
   **Then** không có phiên nào được cấp và người dùng thấy thông báo bị từ chối (HTTP 403)

3. **API cần xác thực** (R1)
   **Given** chưa đăng nhập
   **When** gọi một API `/api/v1/**` không có token
   **Then** nhận 401 theo định dạng Problem Details
   **And** đăng xuất rồi gọi lại cũng nhận 401

4. **Khung dùng được cho epic sau** (R1)
   **Given** repo vừa clone
   **When** chạy build và test của backend và frontend
   **Then** cả hai thành công, kể cả test kiểm ranh giới module (ArchUnit) và Flyway tạo schema trên PostgreSQL 16 thật (Testcontainers)
   **And** có module `core` và chỗ trống cho các module nghiệp vụ

5. **Không lộ secret** (C2)
   **Given** repo sau khi hoàn thành
   **When** tìm client secret Google và mật khẩu DB trong repo
   **Then** không thấy; giá trị chỉ đến từ biến môi trường, `.env.example` chỉ chứa tên biến

## Boundaries

- Thuộc story 1.2: CI/CD, k3s, HTTPS, backup.
- Không có chức năng nghiệp vụ nào ngoài đăng nhập và trang chủ.
- Must not change: ranh giới module và quy ước trong arch-spine.

## References

- parent — _bmad-output/initiative-thanghub/tickets/epic-nen-tang-sso-cicd/epic-nen-tang-sso-cicd.md, Requirements R1
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md (AD-1, AD-2, AD-3, quy ước)

## Notes

- Hitl: chủ dự án tạo OAuth client (Web application) trong Google Cloud Console, thêm redirect URI local, đưa client id/secret qua `.env` (không commit).
- Risk medium: nền móng của mọi epic. Một kiểm tra ngoài tiêu chí: thử đăng nhập bằng một tài khoản Google thứ hai để chắc 403 hoạt động.
- UI tối giản (trang đăng nhập và trang chủ); chưa có UX riêng, người build chọn bố cục đơn giản.

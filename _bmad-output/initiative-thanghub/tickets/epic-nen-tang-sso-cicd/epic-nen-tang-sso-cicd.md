---
type: epic
title: "Chủ dự án đăng nhập Google và thấy trang chủ chạy trên k3s, deploy tự động từ main"
parent: initiative-thanghub
covers: [R1]
after: []
refined: true
risk: medium
---

# Nền tảng, đăng nhập Google và tự deploy

## Description

Khung monorepo (React + Spring Boot modular monolith), đăng nhập Google với allowlist email, Flyway, và pipeline GitHub Actions deploy lên k3s trên server Linux, kèm backup PostgreSQL.

## Outcome

Chủ dự án mở trang ThangHub qua HTTPS, đăng nhập Google và thấy trang chủ; mỗi lần merge vào main tự deploy.

## Requirements

- R1 (parent R1): Chủ dự án đăng nhập bằng Google; email ngoài allowlist bị từ chối; mọi API cần xác thực. Có skeleton module (`core` và các module nghiệp vụ) và Flyway để các epic sau thêm vào.
- R2 (parent R1): Merge vào main tự build image, deploy lên k3s qua HTTPS, trong 30 phút (Good: 15 phút).
- R3 (parent R1): PostgreSQL 16 có backup hằng ngày ra ngoài node và đã thử khôi phục một lần.

## Constraints

- C1 Chỉ email trong `ALLOWED_EMAIL` được cấp phiên (INV-1, AD-2).
- C2 Không secret trong repo; secret ở GitHub Secrets và K8s Secret (INV-4).
- C3 Spring Boot 3.5, Java 21, PostgreSQL 16, React 19 + Vite; modular monolith, ranh giới module kiểm bằng ArchUnit (AD-1).
- C4 Mỗi thay đổi schema là một file Flyway (AD-3).

## Done when

- Mở URL HTTPS, đăng nhập bằng Google của chủ dự án thấy trang chủ; tài khoản Google khác bị từ chối.
- Merge một commit nhỏ vào main và thấy nó chạy trên server dưới 30 phút.
- Có file backup hôm nay và đã khôi phục thử thành công.

## Boundaries

- Thuộc epic khác: mọi chức năng chi tiêu, task, sách, lịch.
- Không làm: staging riêng, Kafka/Redis, gửi email.
- Must not change: ranh giới module và quy ước ở arch-spine.

## References

- parent — _bmad-output/initiative-thanghub/initiative-thanghub.md, Requirements R1
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md (AD-1, AD-2, AD-3, AD-6, AD-7)

## Notes

- Decision: 2026-12-02 server và domain đã có: app chạy tại https://sheetpiano.online trên k3s (câu hỏi cũ về server, domain được trả lời; không còn chặn story 2).
- Decision: 2026-12-02 chia 2 story theo hành trình, không tách setup riêng.
- Decision: 2026-12-02 story 1.1 đóng sang done: chủ dự án xác nhận đã đăng nhập Google thật được vào https://sheetpiano.online.
- Evidence: 2026-12-02 pipeline `.github/workflows/ci-cd.yml` đã có từ story 1.1 và chạy xanh ở mỗi push lên main (test, build image, deploy; khoảng 4 phút, dưới mức 30 phút của R2); `GET /actuator/health` trả UP và `GET /api/v1/me` không token trả 401 trên URL HTTPS. Vì vậy phần R2 của story 1.2 đã đạt trên thực tế.
- Decision: 2026-12-02 phần R3 của story 1.2 (backup hằng ngày **ra ngoài node** và thử khôi phục một lần) hoãn, chủ dự án nói "trước mắt nợ", làm sau. Hiện có CronJob `pg_dump` hằng ngày lưu trên đĩa của node (`/var/backups/thanghub`, giữ 14 ngày), chưa ra ngoài node và chưa có bằng chứng đã thử khôi phục. Story 1.2 giữ mở, chưa refine; epic chưa đóng.
- Open question: backup đẩy ra nơi nào (kho tương thích S3, máy khác qua SSH/rsync, Google Drive)? Chủ dự án chọn khi quay lại story 1.2; Winston tư vấn nếu cần.
- Source conflict: arch-spine AD-6 ghi đẩy image lên GHCR và deploy bằng kubeconfig trong GitHub Secrets; thực tế pipeline dùng Docker Hub và deploy qua SSH (`kubectl` chạy trên server). Cần chủ dự án quyết: sửa arch-spine cho khớp thực tế (qua Winston) hoặc đổi pipeline.

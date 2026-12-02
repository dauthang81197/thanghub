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

- Open question: server Linux/VPS nào, RAM bao nhiêu, domain? Chặn story 2.
- Decision: 2026-12-02 chia 2 story theo hành trình, không tách setup riêng.

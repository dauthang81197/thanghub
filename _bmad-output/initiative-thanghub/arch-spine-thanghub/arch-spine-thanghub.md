---
title: "ThangHub — Architecture Spine"
template: arch-spine
version: 1.0.0
status: final
created: "2026-12-02"
updated: "2026-12-02"
sources: [../prd-thanghub/prd-thanghub.md]
---

# ThangHub — Architecture Spine

## Table of Contents

- [Context and inherited invariants](#context-and-inherited-invariants)
- [Coupling radar](#coupling-radar)
- [Design paradigm and boundaries](#design-paradigm-and-boundaries)
- [Invariants and decisions](#invariants-and-decisions)
- [Consistency conventions](#consistency-conventions)
- [Stack](#stack)
- [Structural seed and operations](#structural-seed-and-operations)
- [Capability map](#capability-map)
- [Explicitly deferred decisions](#explicitly-deferred-decisions)
- [Open questions](#open-questions)

## Context and inherited invariants

Nguồn: [PRD ThangHub](../prd-thanghub/prd-thanghub.md) và [initiative ticket](../initiative-thanghub.md). Dự án greenfield, một người dùng, mức hobby, nên spine giữ mỏng.

| Kế thừa | Ràng buộc với kiến trúc |
|---|---|
| **Một người dùng (INV-1)** | Allowlist email Google; không cần multi-tenant |
| **Không lộ dữ liệu tài chính (INV-2)** | Mọi API cần JWT hợp lệ; HTTPS ở ingress |
| **Không mất dữ liệu (INV-3)** | Backup PostgreSQL định kỳ, có thử khôi phục |
| **Không secret trong repo (INV-4)** | Secret ở GitHub Secrets và K8s Secret |
| **Deploy tự động (OKR-2)** | Passable < 30 phút, Good < 15 phút từ merge đến chạy |
| **Nhắc đúng giờ (OKR-3)** | Passable 95%, Good 99% trong ±1 phút |

## Coupling radar

Các điểm xuyên epic rút từ PRD: một cơ chế auth dùng chung (E01), cơ chế **nhắc việc** mà cả task (E03) và lịch (E05) cùng dùng, danh mục dùng chung giữa chi tiêu và task. Task kiểu Notion (E03) cần lưu nội dung dạng khối, quyết định chi tiết để cho `arch-epic` E03.

## Design paradigm and boundaries

**Modular monolith** (một Spring Boot app, một PostgreSQL, một React SPA). Mỗi epic là một module Java độc lập, giao tiếp qua interface nội bộ, không gọi chéo vào bảng của nhau. Bộ lập lịch nhắc việc chạy trong cùng app.

```mermaid
flowchart LR
  Browser[React SPA] -->|HTTPS + JWT| Ingress[Traefik trong k3s]
  Ingress --> App[Spring Boot monolith]
  App --> PG[(PostgreSQL)]
  App <-->|OIDC| Google[Google SSO]
  subgraph App modules
    core[core: auth, category, reminder]
    exp[expense]
    task[task]
    book[book]
    cal[calendar]
  end
  exp --> core
  task --> core
  book --> core
  cal --> core
```

Hướng phụ thuộc: các module nghiệp vụ chỉ phụ thuộc `core`, không phụ thuộc nhau. Telemetry: Spring Actuator và log JSON; thời gian pipeline đọc từ GitHub Actions (OKR-2); log giờ hẹn so với giờ gửi nhắc (OKR-3).

## Invariants and decisions

### AD-1 — Modular monolith, không microservices
- **Binds:** all
- **Prevents:** tách service sớm làm tăng vận hành cho một người dùng
- **Rule:** một deployable backend; ranh giới module được kiểm bằng ArchUnit trong CI
- **Why:** một người vừa dev vừa ops; K8s đã đủ phức tạp. `[ASSUMPTION: đề xuất của Winston, chờ bạn xác nhận]`

### AD-2 — Đăng nhập Google OIDC, backend cấp phiên bằng JWT ngắn hạn
- **Binds:** all
- **Prevents:** tự quản mật khẩu; ai ngoài allowlist vào được
- **Rule:** Spring Security OAuth2 login; chỉ email trong cấu hình `ALLOWED_EMAIL` được cấp token; access token ngắn hạn + refresh cookie HttpOnly
- **Why:** INV-1, INV-2. Không cần Keycloak.

### AD-3 — PostgreSQL là nguồn dữ liệu duy nhất; migration bằng Flyway
- **Binds:** all
- **Prevents:** schema thay đổi tay, mất đồng bộ giữa môi trường
- **Rule:** mọi thay đổi schema là một file Flyway; mỗi module sở hữu bảng riêng, tiền tố theo module (`expense_`, `task_`, `book_`, `cal_`)

### AD-4 — Không dùng Kafka và Redis ở giai đoạn đầu
- **Binds:** all
- **Prevents:** thêm hạ tầng chưa có nhu cầu (OQ-1 của PRD)
- **Rule:** nhắc việc dùng bảng `reminder` trong PostgreSQL + job quét định kỳ (Spring `@Scheduled`, khóa bằng `FOR UPDATE SKIP LOCKED`); cache trong bộ nhớ (Caffeine) nếu cần. Chỉ thêm Redis/Kafka khi có epic nêu nhu cầu đo được
- **Why:** một instance, tải thấp; job quét mỗi phút đáp ứng OKR-3 (±1 phút). Khi thêm gửi email thì cân nhắc lại.

### AD-5 — Nhắc việc là khái niệm dùng chung ở `core`
- **Binds:** E03, E05
- **Prevents:** hai cơ chế nhắc khác nhau
- **Rule:** module khác tạo/hủy nhắc qua `ReminderService` ở `core`; kênh gửi là interface `NotificationChannel`, hiện chỉ có kênh "trong app"; email là triển khai sau (OQ-2)

### AD-6 — Triển khai trên k3s một node, GitOps tối giản
- **Binds:** E01
- **Prevents:** cụm K8s đầy đủ, hạ tầng thừa
- **Rule:** GitHub Actions build image, đẩy lên GHCR, deploy bằng `kubectl apply`/Helm tới k3s qua kubeconfig lưu trong GitHub Secrets; Traefik (có sẵn trong k3s) làm ingress và TLS (cert-manager hoặc Let's Encrypt)
- **Why:** OKR-2.

### AD-7 — PostgreSQL chạy trong cụm với backup ra ngoài
- **Binds:** E01
- **Prevents:** mất dữ liệu khi node hỏng (INV-3)
- **Rule:** PostgreSQL trong k3s dùng PVC; `pg_dump` hằng ngày bằng CronJob, đẩy sang nơi lưu ngoài node; có script khôi phục được thử một lần ở E01 `[ASSUMPTION]`

## Consistency conventions

| Concern | Convention |
|---|---|
| Đặt tên | Java: package `com.thanghub.<module>`; REST path `/api/v1/<module>/...`; bảng snake_case có tiền tố module |
| ID | UUID v7 cho mọi bản ghi; riêng `core_chat_message` dùng UUID do trình duyệt sinh (v4) để gửi lại không ghi trùng |
| Thời gian | Lưu UTC (`timestamptz`), hiển thị theo múi giờ người dùng (mặc định `Asia/Ho_Chi_Minh`) |
| Tiền | `numeric(14,2)` + mã tiền tệ, không dùng float; mặc định VND |
| Lỗi API | RFC 9457 Problem Details |
| Cấu hình | Biến môi trường 12-factor; không secret trong repo |
| Log | JSON, không ghi dữ liệu tài chính chi tiết |
| Test | JUnit + Testcontainers (PostgreSQL thật); frontend Vitest + Playwright cho luồng chính |
| Mutation | Mọi ghi dữ liệu qua service của module sở hữu; trợ lý chat chỉ ghi sau khi người dùng xác nhận |
| Phân tích bằng SQL | Chỉ đọc view trong schema `ai` bằng role `thanghub_ro`; module sở hữu tự thêm view |

## Stack

| Tên | Phiên bản |
|---|---|
| Spring Boot | 3.5.x (bản 3 mới nhất; theo yêu cầu của bạn, không dùng 4.x). Lưu ý: bản 3.5 đã hết hỗ trợ OSS, chỉ còn các patch cuối; nên lên 4.x khi rảnh. Chốt patch lúc khởi tạo E01 |
| Java | 21 LTS (tương thích Spring Boot 3.5, ổn định, có virtual threads) |
| PostgreSQL | 16.x (theo yêu cầu 14–16; chọn 16 vì 14 hết hỗ trợ từ 2026-11-12). UUID v7 sinh ở ứng dụng, không dùng hàm của PostgreSQL 18 |
| React | 19.x + TypeScript + Vite `[chốt patch khi khởi tạo E01]` |
| k3s | kênh `stable` `[chốt phiên bản khi cài ở E01]` |
| Khác | Flyway, Spring Security OAuth2, Testcontainers, Traefik (kèm k3s), GitHub Actions, GHCR |

## Structural seed and operations

**Môi trường:** `local` (docker compose: app + PostgreSQL) và `prod` (k3s). Không có staging, chạy kiểm thử trong CI.
**Vận hành:** backup `pg_dump` hằng ngày, giữ 14 ngày (không gồm file PDF của sách, nằm trên R2: [ADR](../../../docs/decisions/adr-file-sach-tren-r2.md)); health check qua Actuator; chi phí là một server Linux, cộng Claude API tính phí theo lượt cho trợ lý chat ([ADR](../../../docs/decisions/adr-ai-ghi-chi-tieu-qua-claude.md), [công cụ và xác nhận](../../../docs/decisions/adr-chat-chung-cong-cu-va-xac-nhan.md)).
**Cấu trúc thư mục (monorepo):**

```
thanghub/
  backend/        # Spring Boot, module theo package
  frontend/       # React + Vite
  deploy/         # Dockerfile, manifest/Helm k3s, docker-compose
  .github/workflows/
```

```mermaid
erDiagram
  APP_USER ||--o{ EXPENSE : owns
  APP_USER ||--o{ TASK_PAGE : owns
  APP_USER ||--o{ BOOK : owns
  APP_USER ||--o{ CAL_EVENT : owns
  CATEGORY ||--o{ EXPENSE : classifies
  CATEGORY ||--o{ TASK_PAGE : labels
  CAL_EVENT ||--o{ REMINDER : triggers
  TASK_PAGE ||--o{ REMINDER : triggers
```

## Capability map

| Epic | Vị trí | Chi phối bởi |
|---|---|---|
| E01 Nền tảng, SSO, CI/CD | `core`, `deploy/`, `.github/` | AD-2, AD-3, AD-6, AD-7 |
| E02 Chi tiêu | module `expense` | AD-1, AD-3, quy ước tiền và thời gian |
| E03 Task kiểu Notion | module `task` | AD-1, AD-3, AD-5 |
| E04 Sách | module `book`; file PDF trên Cloudflare R2 ([ADR](../../../docs/decisions/adr-file-sach-tren-r2.md)) | AD-1, AD-3 |
| E05 Lịch và nhắc việc | module `calendar` + `core/reminder` | AD-4, AD-5 |

## Explicitly deferred decisions

| Quyết định | Epic | Khi nào xem lại |
|---|---|---|
| Mô hình lưu nội dung khối kiểu Notion (JSONB hay bảng khối), view bảng/board | E03 | Khi viết `arch-epic` cho E03 |
| Quy tắc lặp lịch (RRULE) | E05 | Khi viết `arch-epic` cho E05 |
| Gửi email nhắc, nhà cung cấp SMTP | E05 | Khi bạn muốn bật email |
| Redis, Kafka | không có | Khi có nhu cầu đo được |
| Nơi lưu backup ngoài node | E01 | Trước khi làm E01 |

## Open questions

- Server Linux ở đâu (VPS nào, bao nhiêu RAM)? (Bạn, trước E01)
- Domain có chưa, hay dùng tạm IP? (Bạn, trước E01)

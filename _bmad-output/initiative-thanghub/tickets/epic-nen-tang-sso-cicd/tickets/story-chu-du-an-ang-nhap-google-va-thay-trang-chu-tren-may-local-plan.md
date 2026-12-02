---
title: 'Chủ dự án đăng nhập Google và thấy trang chủ trên máy local'
type: feature
ticket: '1'
created: '2026-12-02'
status: built
baseline_revision: '420dfac46b8bd6cb7dfe6c0acf611cdba8449c6e'
route: full
route_source: auto
risk: medium
review: quick
review_source: pinned
lenses_ran: [quick-inline]
review_loop_iteration: 0
context:
  - _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md
---

<frozen-after-approval reason="human-owned intent — do not modify unless human renegotiates">

## Intent

**Problem:** Repo chưa có code. Mọi epic sau cần một khung chạy được, có đăng nhập Google và chỉ cho chủ dự án vào.

**Approach:** Dựng monorepo `backend/` (Spring Boot 3.5, Java 21, modular monolith) + `frontend/` (React 19 + Vite + TS) + `deploy/docker-compose.yml` (PostgreSQL 16). Đăng nhập Google OIDC ở backend, cấp JWT ngắn hạn cho email trong `ALLOWED_EMAIL`.

## Boundaries & Constraints

**Always:** Một modular monolith; module chỉ phụ thuộc `core` (ArchUnit kiểm); schema qua Flyway; lỗi API theo RFC 9457; UUID v7 sinh ở ứng dụng; không secret trong repo, `.env.example` chỉ có tên biến; REST dưới `/api/v1`.

**Never:** CI/CD, k3s, HTTPS, backup (story 1.2); chức năng chi tiêu/task/sách/lịch; Kafka/Redis; `user_id` hay multi-tenant (đã hoãn); gửi email.

## I/O & Edge-Case Matrix

| Scenario | Input / State | Expected Output / Behavior | Error Handling |
|----------|--------------|---------------------------|----------------|
| Đăng nhập đúng | Google trả email = `ALLOWED_EMAIL` | Cấp phiên, chuyển về trang chủ hiện email | — |
| Email lạ | Google trả email khác | Không cấp phiên, trang báo bị từ chối | HTTP 403 Problem Details |
| Email chưa xác minh | `email_verified=false` | Từ chối như email lạ | 403 |
| Chưa đăng nhập | `GET /api/v1/me` không token | — | 401 Problem Details |
| Token hết hạn | Access token quá hạn, refresh cookie còn | Cấp token mới tự động | Refresh hỏng → 401, về trang đăng nhập |
| Đăng xuất | `POST /api/v1/auth/logout` | Xóa refresh cookie; gọi API sau đó 401 | — |

</frozen-after-approval>

## Code Map

Repo trống (greenfield), không có gì để tái sử dụng. Cấu trúc theo spine:

- `backend/pom.xml` -- Spring Boot 3.5, Java 21, web, security, oauth2-client, data-jpa, flyway, postgresql, testcontainers, archunit
- `backend/src/main/java/com/thanghub/core/` -- `auth/` (OIDC success handler, JWT service, allowlist), `web/` (Problem Details), `common/` (UUID v7)
- `backend/src/main/resources/db/migration/` -- Flyway; V1 tạo bảng `core_user`, `core_refresh_token`
- `frontend/` -- Vite React TS: trang đăng nhập, trang chủ, client gọi `/api/v1/me`
- `deploy/docker-compose.yml` -- postgres:16, backend, frontend (nginx)
- `.env.example`, `README.md` -- tên biến, các bước tạo Google OAuth client

## Tasks & Acceptance

**Execution:**
- [x] `backend/pom.xml` + `Application.java` -- khung Spring Boot -- nền móng
- [x] `backend/.../core/common/UuidV7.java` -- sinh UUID v7 -- quy ước ID
- [x] `db/migration/V1__core_user.sql` -- bảng `core_user` (id, email, name, created_at), `core_refresh_token` -- lưu phiên
- [x] `core/auth/*` -- OIDC login, kiểm `ALLOWED_EMAIL` và `email_verified`, phát JWT (HS256, secret từ env) + refresh cookie HttpOnly -- AD-2
- [x] `core/web/ProblemDetailsConfig.java`, `SecurityConfig.java` -- 401/403 Problem Details; `/api/v1/**` cần xác thực -- INV-2
- [x] `core/auth/MeController.java` -- `GET /api/v1/me`, `POST /api/v1/auth/logout`, `POST /api/v1/auth/refresh`
- [ ] Test: `AuthIntegrationTest` (Testcontainers PG16; OIDC giả bằng cấu hình/mock), `ArchitectureTest` (ArchUnit), `UuidV7Test`
- [x] `frontend/*` -- trang đăng nhập (nút Google), trang chủ hiện email, xử lý 401/403 -- UI tối giản
- [x] `deploy/docker-compose.yml`, `deploy/*Dockerfile`, `.env.example`, `README.md` -- chạy local và hướng dẫn tạo OAuth client
- [x] `.gitignore` -- loại `.env`, `target/`, `node_modules/`

**Acceptance Criteria:**
- Given compose chạy và `ALLOWED_EMAIL` đúng, when đăng nhập Google, then thấy trang chủ với email, và làm mới vẫn đăng nhập (AC1)
- Given tài khoản khác, when hoàn tất đăng nhập, then 403 và không có phiên (AC2)
- Given chưa đăng nhập hoặc đã đăng xuất, when gọi `/api/v1/**`, then 401 Problem Details (AC3)
- Given repo mới clone, when build và test backend và frontend, then đều xanh gồm ArchUnit và Flyway trên PG16 thật (AC4)
- Given repo hoàn thành, when tìm secret trong repo, then không thấy; chỉ có tên biến trong `.env.example` (AC5)

## Implementation Notes

Triển khai trực tiếp (không dùng subagent). Chạy thật: `mvn verify` 15 test xanh (PostgreSQL 16 qua Testcontainers); `pnpm build` và `pnpm test` xanh; docker compose dựng đủ stack, kiểm tra qua nginx: health UP, `/api/v1/me` 401 problem+json, `/oauth2/authorization/google` chuyển sang Google với redirect_uri đúng README. Quét secret sạch. JWT mang claim `sid` và bị từ chối khi phiên đã thu hồi, nên đăng xuất vô hiệu hóa cả access token cũ (đáp ứng AC3). Kiểm tra bằng tài khoản Google thật là việc của chủ dự án (hitl).

## Plan Change Log

## Review Triage Log

Review `quick` do người build tự rà trong phiên (không có subagent độc lập).

| Verdict | Route | Evidence |
|---|---|---|
| low | defer | Refresh token không xoay vòng sau mỗi lần dùng; token bị lộ sống tới 30 ngày. Chấp nhận cho một người dùng, xem lại khi mở nhiều người |
| low | defer | Cookie `Secure` mặc định false cho local; story 1.2 phải bật `COOKIE_SECURE=true` trên HTTPS |
| false | reject | CSRF tắt ở chain `/api`: refresh/logout dùng cookie SameSite=Lax nên POST chéo site không mang cookie; các API khác dùng bearer |
| false | reject | Mỗi request tra DB để kiểm tra phiên: một người dùng, tải thấp, đổi lại việc đăng xuất có hiệu lực ngay |

## Design Notes

Phiên: access token JWT sống 15 phút trong bộ nhớ trình duyệt; refresh token ngẫu nhiên lưu băm trong `core_refresh_token`, gửi bằng cookie HttpOnly `SameSite=Lax`. Test OIDC không gọi Google thật: dùng profile `test` với `OidcUser` giả; đăng nhập Google thật là kiểm tra thủ công của chủ dự án (hitl).

## Verification

**Commands:**
- `cd backend && mvn -q verify` -- expected: BUILD SUCCESS, test xanh (cần Docker cho Testcontainers)
- `cd frontend && pnpm install && pnpm build && pnpm test` -- expected: build và test xanh
- `docker compose -f deploy/docker-compose.yml config -q` -- expected: hợp lệ
- `grep -rEn "GOCSPX|client_secret\s*=\s*\S{10,}" . --exclude-dir=node_modules --exclude-dir=target` -- expected: không có kết quả

**Manual checks (if no CLI):**
- Chủ dự án tạo OAuth client theo README, `docker compose up`, đăng nhập bằng Google thật, rồi thử một tài khoản Google thứ hai để thấy 403.

## Code Review

### 2026-12-02
Code review: 1 decision-needed, 11 patch, 0 defer, 24 rejected (lenses: blind-hunter, edge-case-hunter, verification-gap, intent-alignment).

- [x] [Review][Decision] README dev flow broken: db port not published, `.env.example` missing DB_URL/FRONTEND_URL/COOKIE_SECURE — `docker compose up db` exposes no port so `mvn spring-boot:run` cannot reach PostgreSQL. Options: (a) publish `127.0.0.1:5432` in main compose; (b) add `deploy/docker-compose.dev.yml` override; (c) only fix README wording. Recommended: (b) — keeps the main compose closed.
- [x] [Review][Patch] Refresh does not re-check the user against ALLOWED_EMAIL; removed account keeps minting tokens up to 30 days [backend/src/main/java/com/thanghub/core/auth/AuthController.java:refresh]
- [x] [Review][Patch] Google login wiring and web chain untested (denyAll, /actuator/health permit, failure redirect, handler invoked directly) [backend/src/test/java/com/thanghub/core/auth/AuthIntegrationTest.java; SecurityConfig.java:web]
- [x] [Review][Patch] COOKIE_SECURE defaults to false; default to true (compose already sets false) [backend/src/main/resources/application.yml]
- [x] [Review][Patch] Logout UI flips to signed-out even if the request fails; session stays active server-side [frontend/src/App.tsx, frontend/src/api.ts]
- [x] [Review][Patch] Stale Authorization header makes permitAll /auth/refresh and /auth/logout return 401 [backend/src/main/java/com/thanghub/core/SecurityConfig.java:api]
- [x] [Review][Patch] MVC errors are not RFC 9457; enable spring.mvc.problemdetails [backend/src/main/resources/application.yml]
- [x] [Review][Patch] toLowerCase() without Locale.ROOT [backend/src/main/java/com/thanghub/core/auth/OidcLoginSuccessHandler.java]
- [x] [Review][Patch] Frontend logout test does not assert POST /api/v1/auth/logout [frontend/src/App.test.tsx]
- [x] [Review][Patch] Cookie Path/Max-Age/Secure and logout cookie clearing untested [AuthIntegrationTest.java]
- [x] [Review][Patch] Expired refresh token/session untested [AuthIntegrationTest.java]
- [x] [Review][Patch] ?error=login_failed banner untested [frontend/src/App.test.tsx]

#### Rejected
- false: CSRF on refresh/logout (SameSite=Lax blocks cross-site cookie); missing iss/aud (self-issued, HS256 pinned); empty JWT_SECRET fails late (fails at startup); unusual pnpm/TS/vite versions (lockfile resolves them); README arch-spine link (file exists).
- low, not worth fixing: refresh rotation, ProblemDetails string JSON (constant inputs), unescaped frontendUrl (operator config), first-login race, session purge, security headers, Dockerfile/nginx/vite polish, 5xx treated as signed-out, name length, ArchUnit vacuous until modules exist, nginx stale IP, startup 502, /error denyAll.

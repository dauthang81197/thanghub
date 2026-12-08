# ThangHub

Ứng dụng quản lý cá nhân: chi tiêu, task, sách, lịch nhắc. Spring Boot 3.5 (Java 21) + React 19 + PostgreSQL 16.

```
backend/   Spring Boot, modular monolith (module `core` + các module nghiệp vụ)
frontend/  React + Vite + TypeScript
deploy/    docker-compose chạy local
```

## 1. Tạo Google OAuth client (làm một lần)

1. Vào [Google Cloud Console](https://console.cloud.google.com/), tạo hoặc chọn một project.
2. **APIs & Services → OAuth consent screen**: chọn *External*, điền tên app, thêm email của bạn vào *Test users*.
3. **APIs & Services → Credentials → Create credentials → OAuth client ID**, loại *Web application*.
4. **Authorized redirect URIs**, thêm:
   - `http://localhost:8081/login/oauth2/code/google` (chạy bằng docker compose)
   - `http://localhost:5173/login/oauth2/code/google` (chạy dev với Vite)
5. Lưu lại *Client ID* và *Client secret*.

### Đẩy sự kiện sang Google Calendar (tùy chọn)

1. **APIs & Services → Library**: bật *Google Calendar API*.
2. **OAuth consent screen**: thêm scope `https://www.googleapis.com/auth/calendar.events`.
3. Thêm vào **Authorized redirect URIs** của client trên: `<địa chỉ app>/api/v1/calendar/google/callback`
   (ví dụ `http://localhost:8081/api/v1/calendar/google/callback`, `http://localhost:5173/api/v1/calendar/google/callback`).
4. Chuyển *Publishing status* sang **In production**. Để ở *Testing*, Google thu hồi quyền sau 7 ngày và phải kết nối lại.
   App cá nhân chưa xác minh sẽ có màn cảnh báo khi cấp quyền; chọn *Advanced* để tiếp tục.
5. Mở trang Lịch, bấm *Kết nối Google Calendar*.

## 2. Chạy bằng Docker Compose

```bash
cp .env.example .env        # rồi điền các giá trị
docker compose -f deploy/docker-compose.yml --env-file .env up --build
```

Mở <http://localhost:8081>, bấm *Đăng nhập bằng Google*. Chỉ tài khoản trong `ALLOWED_EMAIL` vào được; tài khoản khác nhận 403.

## 3. Chạy dev

```bash
docker compose -f deploy/docker-compose.yml -f deploy/docker-compose.dev.yml --env-file .env up db   # chỉ PostgreSQL, mở cổng 5432 trên localhost
cd backend && mvn spring-boot:run    # cần biến môi trường như trong .env.example (đặt thêm COOKIE_SECURE=false khi chạy http)
cd frontend && pnpm install && pnpm dev   # http://localhost:5173, proxy API sang :8080
```

## 4. Test

```bash
cd backend && mvn verify        # cần Docker (Testcontainers chạy PostgreSQL 16 thật)
cd frontend && pnpm test && pnpm build
```

## Cấu trúc frontend

```
frontend/src/
  app/        vỏ ứng dụng: chọn trang, điều hướng, layout
  features/   mỗi chức năng một thư mục (auth, expense, books, calendar, reminders, documentation), công khai qua index.ts
  shared/     ui (component nền trên MUI), theme (token màu), api, hooks, lib
```

`app` dùng `features`, `features` dùng `shared`; chức năng không import lẫn nhau và chỉ `shared` được import `@mui/*` (`src/architecture.test.ts` kiểm).

## Quy ước

Xem [arch-spine](_bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md): module chỉ phụ thuộc `core` (ArchUnit kiểm trong CI), schema đổi qua Flyway, lỗi API theo RFC 9457, không secret trong repo.

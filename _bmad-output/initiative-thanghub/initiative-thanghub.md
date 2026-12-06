---
type: initiative
title: "Một chỗ duy nhất để chủ dự án quản lý chi tiêu, việc cần làm, sách và lịch nhắc"
parent: none
sources: [_bmad-output/initiative-thanghub/prd-thanghub/prd-thanghub.md]
companions: [_bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md]
after: []
risk: medium
---

# ThangHub

## Description

Web app cá nhân tự host cho một người dùng, gom chi tiêu, task kiểu Notion, thư viện sách và nhắc lịch học dưới một lần đăng nhập Google, deploy tự động lên k3s trên server Linux.

## Outcome

Chủ dự án dùng ThangHub hằng ngày thay cho các công cụ rời rạc (OKR-1: ≥5 ngày/tuần có dữ liệu mới; Passable 3).

## Requirements

- R1 (E01): Nền tảng, đăng nhập Google và CI/CD tự deploy lên k3s; mọi epic khác phụ thuộc.
- R2 (E02): Ghi thu/chi theo danh mục và xem báo cáo theo tháng.
- R3 (E03): Task kiểu Notion: trang, khối nội dung, database có view bảng/board, lọc và sắp xếp.
- R4 (E04): Thư viện sách cần đọc với trạng thái muốn đọc/đang đọc/đã đọc và ghi chú.
- R5 (E05): Sự kiện lịch lặp và nhắc việc hiển thị trong app, chủ yếu cho lịch học; gửi email để sau.
- R6 (E06): Ngân sách tháng, mục tiêu tiết kiệm và thu nhập, cùng cảnh báo trong app cho chi tiêu.
- R7 (E07): Học tiếng Anh: ghi lỗi tự do, AI sinh bài ôn trắc nghiệm, buổi ôn 22:00 trên Lịch, task chỉ xong khi đạt 8/10, từ vựng thành flashcard, menu nhóm Học tập.

## Constraints

- C1 Một người dùng (INV-1): chỉ tài khoản Google của chủ dự án truy cập (allowlist email).
- C2 Không lộ dữ liệu tài chính (INV-2): mọi API cần xác thực, truyền tải HTTPS.
- C3 Không mất dữ liệu (INV-3): PostgreSQL có backup định kỳ, khôi phục thử được.
- C4 Không secret trong repo (INV-4).
- C5 Kiến trúc: Spring Boot 3.5/Java 21, PostgreSQL 16, React, k3s, modular monolith, chưa Kafka/Redis (AD-1..AD-7).

## Done when

- Merge vào main chạy trên server dưới 30 phút (Passable), 15 phút (Good) (OKR-2).
- Nhắc việc đến đúng giờ ±1 phút: 95% (Passable), 99% (Good) (OKR-3).
- Chủ dự án có dữ liệu mới ≥3 ngày/tuần (Passable), ≥5 ngày (Good) trong một tháng (OKR-1).
- Trang đầu tải dưới 3 giây.
- Cả 4 chuyên mục dùng được sau một lần đăng nhập Google.

## Boundaries

- Không làm: app mobile native, cộng tác nhiều người, tích hợp ngân hàng tự động, họp video, Kafka/Redis cho đến khi có nhu cầu đo được.
- Tracer path: đăng nhập Google (E01) → ghi một khoản chi (E02) → xem báo cáo tháng, tất cả chạy trên k3s qua pipeline tự động.

## References

- prd — _bmad-output/initiative-thanghub/prd-thanghub/prd-thanghub.md
- architecture — _bmad-output/initiative-thanghub/arch-spine-thanghub/arch-spine-thanghub.md (AD-1..AD-7)

## Notes

- Assumption: các chỉ số OKR do PM đề xuất, chủ dự án chưa xác nhận.
- Open question: server Linux/VPS nào, RAM bao nhiêu, và đã có domain chưa? Chủ dự án trả lời trước khi deploy E01.
- Decision: 2026-12-02 hoãn mở rộng nhiều người dùng và PRD/UX/kiến trúc riêng từng epic; xây chức năng trước. Quyết định bỏ qua các tài liệu đó có hiệu lực lại cho tới khi chủ dự án nhắc.
- Decision: 2026-12-02 thêm epic E06 (cảnh báo và mục tiêu chi tiêu) sau khi chủ dự án duyệt prd-epic; chỉ nhắc trong app.
- Decision: 2026-12-06 thêm epic E07 (học tiếng Anh) sau khi chủ dự án duyệt prd-epic; ảnh flashcard hoãn.
- Parked: mở rộng nhiều người dùng (đổi INV-1, AD-1/AD-2, thêm user_id mọi bảng); làm PRD, UX và kiến trúc riêng cho từng epic.
- Decision: 2026-12-02 arch-spine chấp nhận final với Spring Boot 3.5, Java 21, PostgreSQL 16 theo yêu cầu chủ dự án.

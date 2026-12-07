---
title: "ThangHub — Initiative PRD"
template: prd
label: "Initiative PRD"
version: 1.4.0
description: "Outcomes, guardrails and the epic map for work with several capabilities."
not_for: "Multi-initiative programs (`prd-program`); one capability's detailed requirements (`prd-epic`); deciding whether to build (`opportunity`) or writing down why (`brief`); a hobby project, or an idea to try before committing (`prototype-plan`); a regulated or contracted baseline (`srs`); what a business signs for when the builder is a separate party (`brd`)."
agents: [bmad-agent-pm]
facilitation_order: [problem-and-users, journeys, scope-and-non-goals, okrs, invariants, shared-nouns-and-seams, epic-map, deferred-decisions-and-risks]
guidance: /Users/darius/project/thanghub/.claude/skills/bmod-method/doc-templates/guidance-method.md
rubric: /Users/darius/project/thanghub/.claude/skills/bmod-method/doc-templates/rubric-planning.md
forbid_id_prefixes: [FR]
status: final
created: "2026-12-02"
updated: "2026-12-06"
view: offer
mode: freeform
---

# ThangHub — Initiative PRD

## Table of Contents

- [Problem and users](#problem-and-users)
- [OKRs](#okrs)
- [Scope and non-goals](#scope-and-non-goals)
- [Invariants](#invariants)
- [Shared nouns and seams](#shared-nouns-and-seams)
- [Journeys](#journeys)
- [Epic map](#epic-map)
- [Deferred decisions and risks](#deferred-decisions-and-risks)

## Problem and users

Dự án mới (greenfield), mức rủi ro: cá nhân/hobby. Người dùng duy nhất là chủ dự án; không có người dùng khác. Thông tin đang rải rác ở nhiều công cụ (chi tiêu, task, sách, lịch). ThangHub gom thành một web app tự host để quản lý chi tiêu, task kiểu Notion, thư viện sách cần đọc và nhắc lịch, dưới một lần đăng nhập Google.

## OKRs

**Objective:** Chủ dự án dùng ThangHub hằng ngày thay cho các công cụ rời rạc, và hệ thống tự deploy ổn định.

| ID | Key result | Hiện tại | Passable | Good | Excellent | Đo bằng | Epics |
|---|---|---|---|---|---|---|---|
| **OKR-1 — Dùng hằng ngày** | Số ngày/tuần có ghi nhận dữ liệu (chi tiêu, task, sách hoặc học tiếng Anh) | 0 | 3 | 5 | 7 | Đếm ngày có bản ghi mới (chi tiêu, task, sách, ghi chú tiếng Anh, flashcard, lần làm bài ôn), đọc hằng tháng `[ASSUMPTION: đề xuất của PM]` | E02–E05, E07 |
| **OKR-2 — Deploy tự động** | Thời gian từ merge vào main đến chạy trên server | thủ công | < 30 phút | < 15 phút | < 5 phút | Thời gian chạy GitHub Actions `[ASSUMPTION]` | E01 |
| **OKR-3 — Nhắc lịch đáng tin** | Tỉ lệ nhắc đến đúng giờ (±1 phút) | n/a | 95% | 99% | 99.9% | So giờ gửi nhắc với giờ hẹn trong log `[ASSUMPTION]` | E05 |

Counter-metric: tải trang đầu < 3 giây (giữ OKR-1 không đạt bằng app chậm) `[ASSUMPTION]`.

## Scope and non-goals

**Làm ngay:** đăng nhập Google; chi tiêu (thu/chi, danh mục, báo cáo tháng); task kiểu Notion (trang, khối nội dung, database với board/bảng/lọc/sắp xếp); thư viện sách cần đọc; lịch nhắc việc (học tập, sự kiện); CI/CD, Docker, deploy K8s trên Linux.

**Để sau (khi cần):** dùng Kafka và Redis cho các nhu cầu cụ thể, hai phần này chưa xác định mục đích nên chỉ đưa vào khi có lý do rõ. Họp video. Mở cho người khác dùng.

**Không bao giờ:** app mobile native; cộng tác/chia sẻ nhiều người; tích hợp ngân hàng tự động.

Lưu ý: stack (K8s, Kafka, Redis) nặng so với một người dùng. Đây là lựa chọn của chủ dự án, một phần để học; mình khuyên giữ tối giản cho đến khi có nhu cầu thật.

## Invariants

- **INV-1 — Một người dùng:** chỉ tài khoản Google của chủ dự án truy cập được dữ liệu (allowlist theo email).
- **INV-2 — Không lộ dữ liệu tài chính:** mọi API đều cần xác thực; truyền tải bằng HTTPS.
- **INV-3 — Không mất dữ liệu:** PostgreSQL có sao lưu định kỳ và khôi phục thử được `[ASSUMPTION]`.
- **INV-4 — Không secret trong repo:** khóa và mật khẩu nằm ở secret store của GitHub/K8s.

## Shared nouns and seams

| Noun | Là gì | Trạng thái chính | Nơi giữ bản ghi |
|---|---|---|---|
| Người dùng | Chủ dự án, danh tính từ Google | active | PostgreSQL |
| Danh mục | Nhãn dùng cho chi tiêu và task | active/archived | PostgreSQL |
| Nhắc việc | Thông báo theo giờ hẹn, từ lịch hoặc task | pending/sent | PostgreSQL |
| Ngân sách và mục tiêu | Mức chi cho tháng hoặc danh mục, mục tiêu tiết kiệm và thu nhập (E06) | active/done | PostgreSQL |

Seams: Google OAuth/OIDC (Google sở hữu), email (bật sau, `[OQ-2]`), server Linux chạy K8s (chủ dự án).

```mermaid
flowchart LR
  FE[React] --> API[Spring Boot]
  API --> DB[(PostgreSQL)]
  API <--> G[Google SSO]
  API --> N[Kênh nhắc việc]
```

## Journeys

- **UJ-1 — Ghi chi tiêu:** chủ dự án đăng nhập Google (E01), thêm khoản chi và danh mục (E02), cuối tháng xem báo cáo (E02).
- **UJ-2 — Quản lý việc cần làm:** tạo trang/database task, xem dạng board, hoàn thành (E03), đặt nhắc việc (E05).
- **UJ-3 — Học theo lịch:** thêm sách cần đọc (E04), đặt lịch học lặp lại có nhắc (E05).
- **UJ-4 — Ôn tiếng Anh:** ghi lỗi sai bằng văn bản tự do, AI sinh bài ôn và trắc nghiệm, mỗi lỗi thành task, buổi ôn 22:00 trên Lịch, đạt 8/10 thì task Done (E07); từ vựng thành flashcard.

## Epic map

### E01 — Nền tảng, SSO và CI/CD
Khung React + Spring Boot, đăng nhập Google, Docker, pipeline GitHub Actions, deploy K8s. Xong khi: đăng nhập Google và thấy trang chủ trên server qua pipeline tự động. Moves OKR-2. Cần: không. **Làm đầu tiên**, vì mọi epic khác phụ thuộc.

### E02 — Quản lý chi tiêu
Ghi thu/chi, danh mục, báo cáo tháng. Xong khi: nhập khoản chi và xem tổng theo danh mục của tháng. Moves OKR-1. Cần: E01.

### E06 — Cảnh báo và mục tiêu chi tiêu
Ngân sách tháng (tổng và theo danh mục), mục tiêu tiết kiệm và thu nhập, cảnh báo trong app (sắp chạm hoặc vượt, dự báo cuối tháng, chi bất thường, nhắc ghi). Xong khi: đặt ngân sách và thấy cảnh báo khi chi đạt 80%. Moves OKR-1. Cần: E02. Chi tiết: [prd-epic](../tickets/epic-canh-bao-muc-tieu-chi-tieu/prd-epic-canh-bao-muc-tieu/prd-epic-canh-bao-muc-tieu.md).

### E03 — Task kiểu Notion
Trang, khối nội dung, database với các view (bảng, board), lọc/sắp xếp, tương tự Notion. Xong khi: tạo database task, kéo thả board, soạn nội dung trang. Moves OKR-1. Cần: E01. Epic lớn nhất và nhiều rủi ro nhất; cần tách nhỏ ở bước PO.
Saved for this epic: "làm tương tự các chức năng của Notion" (phạm vi chi tiết chốt ở epic PRD).

### E04 — Thư viện sách cần đọc
Danh sách sách, trạng thái (muốn đọc/đang đọc/đã đọc), ghi chú. Xong khi: thêm sách và đổi trạng thái. Moves OKR-1. Cần: E01.

### E05 — Calendar và nhắc việc
Sự kiện, lặp lại, nhắc việc theo giờ, chủ yếu cho lịch học. Nhắc hiển thị trong app trước; gửi email để sau. Xong khi: tạo sự kiện lặp và thấy nhắc đúng giờ trong app. Moves OKR-1, OKR-3. Cần: E01.

### E07 — Học tiếng Anh
Nhóm menu Học tập (Sách và Học tiếng Anh); ghi lỗi tiếng Anh tự do, AI sinh bài ôn có công thức và 10 câu trắc nghiệm; mỗi lỗi thành task, gom 4–5 task thành buổi 22:00 trên Lịch có nhắc; task chỉ Done khi đạt 8/10; từ vựng thành flashcard (ảnh để sau). Xong khi: ghi lỗi, thấy buổi ôn 22:00 và hoàn thành task bằng bài trắc nghiệm. Moves OKR-1, OKR-3. Cần: E01, E03, E05. Chi tiết: [prd-epic](../tickets/epic-hoc-tieng-anh/prd-epic-hoc-tieng-anh/prd-epic-hoc-tieng-anh.md).

Thứ tự đề xuất: E01, rồi E02 (vertical slice đơn giản nhất để kiểm chứng stack), rồi E04, E05, E03.

## Deferred decisions and risks

| ID | Câu hỏi | Ai/epic quyết | Khi nào cần |
|---|---|---|---|
| **OQ-1 — Kafka/Redis dùng vào đâu** | Chủ dự án quyết khi có nhu cầu cụ thể | Chủ dự án | Khi cần thực sự, có thể trong E05 |
| **OQ-2 — Gửi email nhắc việc** | Kênh đã chọn là email; trước mắt chưa gửi mail, chỉ hiển thị nhắc trong app. Khi nào bật gửi email thì quyết nhà cung cấp SMTP | E05 | Khi bạn muốn bật gửi mail |
| **OQ-3 — Hosting** | Đã chốt k3s trên server Linux; còn lại domain và chi tiết server | E01 | Trước khi làm E01 |
| **OQ-4 — Phạm vi Notion** | Mức tính năng tối thiểu của E03 | E03 | Trước khi làm E03 |

Rủi ro: (1) E03 quá lớn, mitigation: chia nhỏ ở PO, ra bản tối thiểu trước. (2) Stack nặng so với một người dùng, mitigation: dùng k3s (đã chốt), thêm Kafka/Redis sau. (3) Một người vừa phát triển vừa vận hành, mitigation: tự động hóa CI/CD ở E01.

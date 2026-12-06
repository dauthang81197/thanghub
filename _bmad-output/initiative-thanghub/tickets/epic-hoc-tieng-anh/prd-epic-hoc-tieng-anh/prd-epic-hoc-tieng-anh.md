---
title: "Học tiếng Anh"
template: prd-epic
label: "Epic PRD"
version: 1.1.0
description: "One capability's requirements, with or without a parent PRD: journeys, FRs, rules, measures."
not_for: "Work with several capabilities, which needs its outcomes and epic map first (`prd`); a hobby project, or an idea to try before committing (`prototype-plan`); a single story, which is a story ticket from Sofia (`bmad-agent-po`); a regulated or contracted baseline (`srs`)."
agents: [bmad-agent-pm]
facilitation_order: [context, journeys-and-flows, rules-edge-cases-and-failure-modes, requirements, instrumentation, seams, product-specifics, changes-to-the-parent, chunky-story-slice-map, open-questions]
guidance: /Users/darius/project/thanghub/.claude/skills/bmod-method/doc-templates/guidance-method.md
rubric: /Users/darius/project/thanghub/.claude/skills/bmod-method/doc-templates/rubric-planning.md
status: final
created: "2026-12-06"
updated: "2026-12-06"
view: offer
mode: freeform
---

# Học tiếng Anh

## Table of Contents

- [Context](#context)
- [Journeys and flows](#journeys-and-flows)
- [Requirements](#requirements)
- [Rules, edge cases and failure modes](#rules-edge-cases-and-failure-modes)
- [Instrumentation](#instrumentation)
- [Seams](#seams)
- [Product specifics](#product-specifics)
- [Changes to the parent](#changes-to-the-parent)
- [Chunky story slice map](#chunky-story-slice-map)
- [Open questions](#open-questions)

## Context

Epic cha: [ThangHub — Initiative PRD](../../../prd-thanghub/prd-thanghub.md). Epic này cho chủ dự án ghi lỗi tiếng Anh bằng một đoạn văn tự do, để AI biến mỗi lỗi thành một bài ôn có công thức, diễn giải dễ hiểu và 10 câu trắc nghiệm, rồi tự xếp các bài ôn thành buổi học 22:00 trên Lịch. Từ vựng đã học được tổng hợp thành flashcard để nhớ, không sinh task.

- **OKR nhích:** dùng hằng ngày (OKR-1) và nhắc đúng giờ (OKR-3); mức đích chưa chốt `[ASSUMPTION: giữ band đã đặt ở PRD cha]`.
- **Bất biến bám sát:** một người dùng (INV-1), API cần xác thực (INV-2), không mất dữ liệu (INV-3), không secret trong repo, kể cả khóa AI (INV-4).
- **Nằm ngoài epic này:** lặp lại giãn cách, nút đã nhớ/chưa nhớ (chủ dự án đã bỏ), phát âm, flashcard lật thẻ kiểu chấm điểm `[ASSUMPTION: chưa được xác nhận riêng]`.

## Journeys and flows

**E07-UJ-1 — Ghi lỗi sai và có buổi ôn tối nay.** Thắng dùng tiếng Anh cả ngày, tối đó có vài lỗi muốn ôn.
1. Mở menu Học tập, vào Học tiếng Anh, gõ một đoạn tự do như "hôm nay mình sai: I have went to school, he don't like coffee, ..." rồi gửi (E07-FR-02).
2. Server nhờ AI tách đoạn đó thành từng lỗi. Mỗi lỗi có tên, diễn giải dễ hiểu, công thức ngữ pháp kèm lưu ý, ví dụ đúng và sai, và 10 câu trắc nghiệm; tất cả được lưu vào database (E07-FR-03).
3. Mỗi lỗi thành một task trong module Task; cứ 4–5 task gom thành một buổi, đặt vào 22:00 trên Lịch (E07-FR-05, E07-FR-06).
4. Đến 22:00, nhắc hiện trong app (E07-FR-07). Thắng mở task, đọc công thức, làm 10 câu và nộp (E07-FR-08).
5. Đạt từ 8/10 câu đúng thì task tự thành Done; chưa đạt thì thấy đáp án đúng kèm giải thích và làm lại (E07-FR-09). Thắng không tự kéo task sang Done được (E07-FR-10).
6. Khi mọi task của buổi đã Done thì buổi ôn xong.

**E07-UJ-2 — Ghi từ vựng thành flashcard.** Thắng gõ các từ vừa học; hệ thống tạo thẻ có từ, nghĩa, ví dụ và ảnh nếu lấy được (ảnh lưu trên Cloudflare R2), rồi lưu vào database để xem lại (E07-FR-11, E07-FR-12, E07-FR-13).

```mermaid
flowchart LR
  A[Gõ đoạn lỗi tự do] --> B[AI tách lỗi + sinh bài ôn]
  B --> C[Lưu DB]
  C --> D[Mỗi lỗi = 1 task]
  D --> E[4-5 task = 1 buổi 22:00 trên Lịch]
  E --> F[Nhắc trong app]
  F --> G[Làm 10 câu trắc nghiệm]
  G -->|>= 8/10| H[Task Done]
  G -->|< 8/10| G
```

## Requirements

- **E07-FR-01 — Nhóm menu Học tập:** "Chủ dự án thấy nhóm Học tập trong menu, gồm Sách và Học tiếng Anh; Sách vẫn mở được như trước."
- **E07-FR-02 — Ghi lỗi bằng văn bản tự do:** "Chủ dự án gửi một đoạn văn tự do mô tả các lỗi cần ôn, không cần điền form."
- **E07-FR-03 — Bài ôn do AI sinh:** "Với mỗi lỗi AI tách ra, hệ thống lưu tên lỗi, diễn giải dễ hiểu, công thức ngữ pháp và lưu ý, ví dụ đúng và sai, và 10 câu trắc nghiệm có đáp án và giải thích; chủ dự án xem lại được bài ôn bất cứ lúc nào."
- **E07-FR-04 — AI lỗi không mất ghi chú:** "Khi AI lỗi hoặc trả kết quả không dùng được, ghi chú của chủ dự án vẫn được lưu và chủ dự án thử lại được."
- **E07-FR-05 — Mỗi lỗi một task:** "Mỗi lỗi sinh đúng một task ôn trong module Task, hạn là ngày của buổi ôn."
- **E07-FR-06 — Gom thành buổi 22:00:** "Hệ thống gom các task ôn, mỗi buổi 4–5 task, thành một sự kiện lúc 22:00 trên Lịch."
- **E07-FR-07 — Nhắc buổi ôn:** "Chủ dự án nhận nhắc trong app đúng giờ buổi ôn (qua ReminderService dùng chung)."
- **E07-FR-08 — Làm trắc nghiệm:** "Từ task ôn, chủ dự án đọc công thức và làm 10 câu trắc nghiệm rồi nộp bài."
- **E07-FR-09 — Ngưỡng đạt 8/10:** "Nộp bài đúng từ 8/10 câu trở lên thì task tự chuyển Done; dưới 8 thì chủ dự án thấy câu sai với đáp án đúng và giải thích, rồi làm lại được."
- **E07-FR-10 — Khóa trạng thái Done:** "Module Task không cho đổi trạng thái của task ôn sang Done bằng tay, từ bảng, board, trợ lý chat hay API; chỉ bài trắc nghiệm đạt mới đổi được."
- **E07-FR-11 — Flashcard từ vựng:** "Chủ dự án gửi từ vựng đã học bằng văn bản tự do và hệ thống tạo flashcard lưu vào database, không sinh task."
- **E07-FR-12 — Ảnh flashcard (nợ kỹ thuật, làm sau):** "Khi lấy được ảnh minh họa cho một thẻ, ảnh lưu trên Cloudflare R2 và hiện trên thẻ; không có ảnh thì thẻ vẫn dùng được."
- **E07-FR-13 — Quản lý flashcard:** "Chủ dự án xem, tìm, sửa và xóa flashcard."

## Rules, edge cases and failure modes

| Trường hợp | Sản phẩm làm gì |
|---|---|
| AI hết hạn mức, timeout hoặc mất mạng khi tách lỗi | Lưu ghi chú, báo "chưa có bài ôn, thử lại"; chưa tạo task |
| AI trả bài ôn thiếu hoặc sai cấu trúc (không đủ 10 câu, câu không có đúng một đáp án) | Coi như lỗi, không lưu bài hỏng, cho thử lại |
| Đoạn ghi chú không có lỗi nào tách được | Báo không tìm thấy lỗi nào, không tạo task |
| Gửi sau 22:00 | Buổi ôn đặt 22:00 ngày hôm sau |
| Có hơn 5 lỗi trong một lần gửi | Chia nhiều buổi 4–5 task, rải các ngày liên tiếp lúc 22:00 |
| Làm lại trắc nghiệm | Dùng lại bộ 10 câu đã lưu, xáo thứ tự câu và đáp án; đủ 8/10 là qua |
| Cố đổi task ôn sang Done bằng tay | Từ chối với lỗi rõ ràng (RFC 9457, kèm `field`); các trạng thái khác đổi tự do |
| Xóa task ôn hoặc sự kiện buổi ôn | Bài ôn vẫn còn trong Học tiếng Anh; xóa sự kiện không xóa task |
| Lấy ảnh flashcard thất bại | Thẻ lưu không ảnh, không chặn việc tạo thẻ |
| Gửi lại cùng một lỗi nhiều lần | Cho phép, mỗi lần là một bài ôn mới |

## Instrumentation

- **OKR-1 (dùng hằng ngày):** ghi chú lỗi, flashcard và lần nộp trắc nghiệm mang thời điểm tạo UTC để đếm ngày có ghi nhận; số liệu này cần cộng vào phép đếm của OKR-1 (xem Changes to the parent). Đọc hằng tháng cùng cách với các epic khác.
- **OKR-3 (nhắc đúng giờ):** dùng log giao nhắc sẵn có của `ReminderService`; buổi ôn là một nguồn nhắc thêm.
- **Chất lượng bài ôn:** lưu số lần nộp và điểm mỗi lần để biết một task phải làm lại bao nhiêu lần `[ASSUMPTION: để chủ dự án tự đọc]`.

## Seams

| Phía bên kia | Epic này cần hoặc đưa gì | Khi không dùng được |
|---|---|---|
| Module Task (E03) | Tạo task ôn; khóa đổi sang Done với loại task này | Không tạo được task thì buổi ôn không tạo, ghi chú vẫn lưu |
| Module Lịch (E05) | Tạo sự kiện buổi ôn 22:00 | Bài ôn và task vẫn có, báo chưa xếp được lịch |
| `ReminderService` (AD-5) | Nhắc trong app đúng giờ buổi ôn | Task vẫn thấy trên bảng |
| AI (`ClaudeClient` ở `core/assistant`) | Tách lỗi, sinh bài ôn, tạo flashcard | Xem bảng Rules |
| Cloudflare R2 | Lưu ảnh flashcard ([ADR file sách trên R2](../../../../../docs/decisions/adr-file-sach-tren-r2.md)) | Thẻ không ảnh |
| Menu (E04 Sách) | Nhóm Học tập chứa Sách | Sách vẫn mở được qua đường cũ |

## Product specifics

### AI quyết định điều chủ dự án đọc
- **Không được làm:** bịa quy tắc ngữ pháp, tạo câu hỏi có hai đáp án đúng hoặc không có đáp án đúng, trả bài ôn không khớp lỗi đã ghi.
- **Ngôn ngữ:** diễn giải bằng tiếng Việt, ví dụ tiếng Anh `[ASSUMPTION]`.
- **Ngưỡng ship:** bài ôn qua kiểm cấu trúc tự động (đủ 10 câu, mỗi câu một đáp án đúng) và chủ dự án đọc thử 5 bài thật thấy dùng được `[ASSUMPTION]`.
- **Fallback:** lỗi, từ chối hoặc hết hạn mức thì xem Rules; không tự đổi nội dung đã lưu.

## Changes to the parent

Đã áp dụng vào [PRD cha](../../../prd-thanghub/prd-thanghub.md) (2026-12-06, chủ dự án đồng ý):
1. Thêm E07 vào epic map và hành trình UJ-4 "Ôn tiếng Anh".
2. OKR-1: nguồn đếm thêm ghi chú tiếng Anh, flashcard và lần làm bài.

Còn lại, Sofia hoặc Winston xử lý khi cắt story:
- Epic Task (E03) cần khái niệm "task bị khóa trạng thái Done".
- Epic Sách (E04) đổi chỗ trong menu nhóm Học tập.
- Chưa có AD cho việc lưu bài ôn và gọi AI trong module mới (thuộc arch-epic).

## Chunky story slice map

| Story | Kết quả | Hành trình |
|---|---|---|
| S1 | Menu Học tập, gửi ghi chú lỗi tự do và xem bài ôn do AI sinh (công thức, diễn giải, 10 câu) | UJ-1 bước 1–2 |
| S2 | Mỗi lỗi thành task, buổi 22:00 trên Lịch và nhắc trong app | UJ-1 bước 3–4 |
| S3 | Làm trắc nghiệm, đạt 8/10 mới Done, Task chặn đổi Done bằng tay | UJ-1 bước 4–6 |
| S4 | Từ vựng thành flashcard lưu database | UJ-2 |
| S5 | Ảnh flashcard lưu R2. **Nợ kỹ thuật, chủ dự án chưa cần làm ngay** (chờ chốt nguồn ảnh) | UJ-2 |

| FR | Story |
|---|---|
| E07-FR-01, 02, 03, 04 | S1 |
| E07-FR-05, 06, 07 | S2 |
| E07-FR-08, 09, 10 | S3 |
| E07-FR-11, 13 | S4 |
| E07-FR-12 | S5 |

Đo lường (Instrumentation) rơi vào S1–S4 qua thời điểm tạo bản ghi và lần nộp bài.

## Open questions

- **E07-OQ-1 — Nguồn ảnh flashcard:** Claude không tạo hoặc tìm ảnh thật. Cần chọn dịch vụ tạo ảnh hoặc tìm ảnh. Chủ: Thắng, cần trước S5 (đã hoãn), chặn E07-FR-12.
- **E07-OQ-2 — Múi giờ 22:00:** hiểu là giờ Việt Nam (UTC+7) `[ASSUMPTION]`. Chủ: Thắng, cần trước S2.

Đã chốt: chi phí AI do chủ dự án nạp tiền trong API, không đặt mức trần trong app (2026-12-06).

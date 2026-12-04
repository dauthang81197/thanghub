- source_plan: `_bmad-output/initiative-thanghub/tickets/epic-nen-tang-sso-cicd/tickets/story-chu-du-an-ang-nhap-google-va-thay-trang-chu-tren-may-local-plan.md`
  summary: Xoay vòng refresh token sau mỗi lần dùng.
  evidence: Token lộ vẫn dùng được tới 30 ngày; chấp nhận khi một người dùng, cần xem lại khi mở nhiều người.
- source_plan: `_bmad-output/initiative-thanghub/tickets/epic-nen-tang-sso-cicd/tickets/story-chu-du-an-ang-nhap-google-va-thay-trang-chu-tren-may-local-plan.md`
  summary: Bật COOKIE_SECURE=true và HTTPS khi deploy (story 1.2).
  evidence: Compose local để cookie không Secure; trên k3s phải bật qua biến môi trường.

- source_plan: `/Users/darius/project/thanghub/_bmad-output/initiative-thanghub/plan-chat-chung-dot-1-chi-tieu.md`
  summary: Một câu SQL phân tích tạo giá trị cực lớn vẫn có thể làm PostgreSQL hết bộ nhớ.
  evidence: `maxResultBuffer` chỉ chặn phía backend; `select repeat('x', 300000000)` vẫn được cấp phát trong tiến trình database (giới hạn 384Mi). Câu SQL do model viết nên khó xảy ra; cách chặn cần giới hạn phía database.

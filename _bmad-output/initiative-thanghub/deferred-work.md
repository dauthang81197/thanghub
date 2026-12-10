- source_plan: `_bmad-output/initiative-thanghub/tickets/epic-nen-tang-sso-cicd/tickets/story-chu-du-an-ang-nhap-google-va-thay-trang-chu-tren-may-local-plan.md`
  summary: Xoay vòng refresh token sau mỗi lần dùng.
  evidence: Token lộ vẫn dùng được tới 30 ngày; chấp nhận khi một người dùng, cần xem lại khi mở nhiều người.
- source_plan: `_bmad-output/initiative-thanghub/tickets/epic-nen-tang-sso-cicd/tickets/story-chu-du-an-ang-nhap-google-va-thay-trang-chu-tren-may-local-plan.md`
  summary: Bật COOKIE_SECURE=true và HTTPS khi deploy (story 1.2).
  evidence: Compose local để cookie không Secure; trên k3s phải bật qua biến môi trường.

- source_plan: `/Users/darius/project/thanghub/_bmad-output/initiative-thanghub/plan-chat-chung-dot-1-chi-tieu.md`
  summary: Một câu SQL phân tích tạo giá trị cực lớn vẫn có thể làm PostgreSQL hết bộ nhớ.
  evidence: `maxResultBuffer` chỉ chặn phía backend; `select repeat('x', 300000000)` vẫn được cấp phát trong tiến trình database (giới hạn 384Mi). Câu SQL do model viết nên khó xảy ra; cách chặn cần giới hạn phía database.

- source_plan: none
  summary: Thêm vào module Chi tiêu các màn tương ứng sheet Kế hoạch tiết kiệm, Quỹ dự phòng, Dự báo đến Tết và Cảnh báo của sổ Excel theo dõi tiết kiệm.
  evidence: Tách khỏi yêu cầu đưa toàn bộ Excel vào Chi tiêu; người dùng chọn làm đợt 1 (nhập giao dịch và tổng quan) trước.

- source_plan: none
  summary: Mỗi khi dữ liệu Chi tiêu thay đổi thì cập nhật ra file Excel và sao lưu file đó lên Cloudflare R2 hoặc Google Drive.
  evidence: Tách khỏi yêu cầu đưa toàn bộ Excel vào Chi tiêu; người dùng chọn làm đợt 1 trước.

- source_plan: `_bmad-output/initiative-thanghub/plan-chi-tieu-xuat-excel-sao-luu.md`
  summary: Khi có hơn 5000 khoản, file do app xuất (và mọi bản sao lưu) không nhập lại được vì "Nhập Excel" giới hạn 5000 dòng.
  evidence: `ExportWorkbook` ghi mọi khoản, `WorkbookReader.MAX_ROWS` từ chối cả file; giới hạn này đã được duyệt trong plan-chi-tieu-nhap-excel.md nên chưa đổi. Còn nhiều năm mới tới ngưỡng.

- source_plan: none
  summary: Khóa học tiếng Anh — cúp mỗi bài, tổng cúp, tiến độ x/y Units, nhiệm vụ hoàn thành khóa, tab Study Plan và Khóa học bổ trợ.
  evidence: Tách khỏi yêu cầu module khóa học (2026-12-10); chủ dự án chọn làm trước lát mỏng tạo nội dung + học và nộp bài.
- source_plan: none
  summary: Khóa học tiếng Anh — thêm dạng bài tập ngoài điền chỗ trống (trắc nghiệm, chép chính tả) và Tài liệu học tập đính kèm bài.
  evidence: Tách khỏi yêu cầu module khóa học (2026-12-10); lát đầu chỉ làm dạng điền chỗ trống.

# ADR: File PDF của sách lưu trên Cloudflare R2

- Ngày: 2026-12-04
- Trạng thái: đã quyết (chủ dự án chọn R2)

## Bối cảnh

Module Sách cần giữ file PDF, tối đa 50 MB mỗi file. Máy chủ chỉ có một node, `pg_dump` hằng ngày giữ 14 bản trên chính đĩa đó; để file trong PostgreSQL sẽ làm bản dump phình theo thư viện.

## Quyết định

- File nằm trong một bucket R2 riêng tư, truy cập qua S3 API (AWS SDK v2). PostgreSQL chỉ giữ key, tên, dung lượng và trang đang đọc.
- File đi qua backend khi tải lên và khi đọc. Khóa R2 chỉ ở backend; không có presigned URL, không cấu hình CORS.
- Thiếu cấu hình R2 thì app vẫn chạy, các API file trả 503.

## Hệ quả

- Thêm một dịch vụ ngoài và bốn biến môi trường `R2_*`.
- `pg_dump` không bao gồm file (nằm ngoài INV-3). File đã xóa hoặc thay là mất hẳn.
- Xóa object thất bại thì để lại file mồ côi trên R2; backend ghi key vào log.
- Mỗi lần mở sách tải cả file qua backend.

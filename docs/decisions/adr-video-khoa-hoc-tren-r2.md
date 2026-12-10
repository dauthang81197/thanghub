# ADR: Video và ảnh bìa khóa học trên Cloudflare R2, phát bằng link ký sẵn

- Ngày: 2026-12-10
- Trạng thái: đã quyết (chủ dự án chọn tải qua backend, 500 MB)
- Liên quan: [ADR file sách trên R2](adr-file-sach-tren-r2.md)

## Bối cảnh

Module Khóa học (`course`) cần lưu video bài học (đến 500 MB) và ảnh bìa (đến 5 MB). Video phải tua được trong thẻ `<video>`; thẻ này không gửi được JWT (access token chỉ nằm trong bộ nhớ trang), và tải cả file về trình duyệt trước khi phát là không dùng được với video lớn.

## Quyết định

- Dùng cùng bucket R2 riêng tư của Sách, key dưới `courses/videos/…` và `courses/covers/…`. PostgreSQL chỉ giữ key, tên và dung lượng.
- Tải lên đi qua backend như PDF Sách: không presigned PUT, không cấu hình CORS. Trần multipart chung nâng lên 500 MB; mỗi service tự giữ giới hạn của mình (PDF 50 MB, video 500 MB, ảnh 5 MB) và kiểm byte đầu file (mp4/webm, jpg/png/webp).
- Đọc bằng **presigned GET** có hạn 6 giờ, ký tại backend (không gọi R2), trả trong dữ liệu bài và khóa. Đây là điểm khác ADR Sách. GET từ `<video>`/`<img>` không cần CORS, và R2 trả theo Range nên tua được.

## Hệ quả

- Ai có link thì xem được file đến khi link hết hạn. Chấp nhận được cho app một người dùng; link không ghi vào log.
- Video không đi qua backend khi phát, nên không tốn băng thông máy chủ.
- nginx của frontend (`frontend/nginx.conf`) có khối riêng cho `/api/v1/course/` với `client_max_body_size 501m`; proxy nginx-proxy-manager trước app cũng phải cho body đến 501 MB.
- Thiếu cấu hình R2 thì app vẫn chạy: API tải lên trả 503, trang học không có video và ảnh bìa.
- Xóa bài hoặc khóa xóa file sau khi commit; lỗi xóa chỉ để lại file mồ côi và ghi key vào log.

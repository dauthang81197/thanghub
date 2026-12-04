# ADR: Che số liệu lương trên màn hình bằng mã PIN

Bối cảnh: chủ dự án không muốn người xung quanh nhìn thấy lương. Quyết định (chủ dự án, 2026-12-04): mặc định che lương và mọi số suy ra được lương; mở bằng mã PIN do máy chủ kiểm tra (`POST /api/v1/privacy/unlock`), mã lấy từ cấu hình `EXPENSE_PIN` vì repo công khai; tự che lại khi rời màn, rời app hay không thao tác; chat cũng đòi mã. Trạng thái dùng chung đặt ở `shared/privacy` để các feature không phải import nhau.

Hệ quả: đây chỉ là che màn hình. API vẫn trả đủ số cho phiên đăng nhập, nên không chống được người cầm máy và biết kỹ thuật. Thêm chỗ nào hiện số liên quan tới thu nhập thì phải dùng `usePrivacy`. Chưa cấu hình mã thì không mở được và không mở được chat. Số lần nhập sai đếm trong bộ nhớ, khởi động lại là quên. Nguồn: [plan](../../_bmad-output/initiative-thanghub/plan-chi-tieu-che-luong.md).

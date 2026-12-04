---
name: ThangHub
status: final
sources:
  - ../prd-thanghub/prd-thanghub.md
  - ../arch-spine-thanghub/arch-spine-thanghub.md
  - ../tickets/epic-quan-ly-chi-tieu/epic-quan-ly-chi-tieu.md
companions:
  - DESIGN.md
updated: 2026-12-02
---

# ThangHub — Experience Spine

## Foundation

Ứng dụng web một người dùng (chủ dự án), tiếng Việt, React 19 + TypeScript + Vite, component nền dựng trên MUI (`frontend/src/shared/ui`). Dùng chủ yếu trên máy tính, điện thoại vẫn dùng được (một cột, thanh tab dưới). Nền sáng hoặc tối theo cài đặt hệ thống. `DESIGN.md` là nguồn của mọi giá trị hình ảnh; tài liệu này là hành vi. Khi mockup mâu thuẫn với hai tài liệu này thì tài liệu thắng.

## Information Architecture

| Bề mặt | Vào từ đâu | Mục đích |
|---|---|---|
| Đăng nhập | Chưa có phiên, hoặc đăng xuất | Một nút "Đăng nhập bằng Google"; báo lỗi nếu bị từ chối |
| Chi tiêu · Tổng quan | Mục "Chi tiêu" trên thanh điều hướng, trang mặc định sau đăng nhập | Dashboard tháng: tổng, theo danh mục, danh sách khoản, chuyển tháng |
| Chi tiêu · Tổng hợp | Tab "Tổng hợp" | Bảng theo tháng (thu, chi, tiết kiệm, tỷ lệ, chi trung bình ngày), thanh so sánh, chi theo danh mục × tháng (bảng kéo ngang, cột đầu đứng yên), chi theo ngày của tháng chọn |
| Nhập Excel | Nút "Nhập Excel" ở Tổng quan và Tổng hợp | Chọn file, xem trước (khoản mới, đã có, dòng lỗi, tổng từng tháng), "Nhập N khoản" mới ghi |
| Chi tiêu · Số dư hiện tại | Đầu tab Tổng quan | Tổng tiền hôm nay, tiết kiệm trong đó, ngoài tiết kiệm; mốc và thu chi sau mốc; "Sửa mốc" sang tab Kế hoạch. Chưa có kế hoạch thì mời lập |
| Xuất Excel | Nút "Xuất Excel" cạnh "Nhập Excel" | Hộp thoại: "Tải file Excel hiện tại" (nút chính), tình trạng sao lưu (bản mới nhất, còn thay đổi chưa sao lưu, lỗi gần nhất), "Sao lưu ngay", danh sách bản theo ngày có "Tải". Chưa cấu hình nơi lưu thì chỉ còn tải file hiện tại |
| Chi tiêu · Kế hoạch | Tab "Kế hoạch" | Chưa có kế hoạch: "Điền từ Excel" hoặc "Nhập tay". Có rồi: hôm nay và kỳ lương này (trạng thái bằng chữ, màu chỉ phụ trợ), còn tiêu đến ngày lương, dự báo từng kỳ đến Tết (kỳ chưa bắt đầu ghi "–"), quỹ dự phòng 12 kỳ, quy tắc. "Sửa giả định" mở hộp thoại; đọc Excel chỉ điền vào form, "Lưu" mới ghi. Cảnh báo của kế hoạch hiện cùng băng cảnh báo ngân sách ở Tổng quan |
| Chi tiêu · Danh mục | Tab "Danh mục" trong Chi tiêu | Tạo, đổi tên, lưu trữ, bỏ lưu trữ danh mục |
| Ghi hoặc sửa khoản | Nút "Thêm khoản" hoặc "Sửa" ở một dòng | Hộp thoại (máy tính) hoặc ngăn kéo dưới (điện thoại) |
| Tài khoản | Menu cuối thanh bên (máy tính) hoặc mục cuối thanh tab (điện thoại) | Email đang đăng nhập, Đăng xuất |
| Sách | Mục "Sách" trên thanh điều hướng | Danh sách sách cần đọc; mỗi sách tối đa một loại gõ tự do (gợi ý loại đã dùng), nhãn loại trên dòng, ô "Lọc theo loại" chỉ hiện khi đã có loại, có mục "Chưa phân loại". Nút "Import PDF" tạo sách từ file; dòng sách có "Gắn PDF"/"Thay PDF" (thay thì hỏi lại) và "Đọc": trình đọc thay chỗ danh sách, lật trang, nhảy trang, thu phóng, phím ← →, nhớ trang |
| Lịch | Mục "Lịch" trên thanh điều hướng | Lưới tháng (thứ Hai đầu tuần) gồm sự kiện và task, trước/sau/"Hôm nay", phím ← → khi thanh tháng có focus; đầu trang ghi sự kiện hôm nay, task đến hạn hôm nay và quá hạn (bấm ra danh sách). Bấm ngày: hộp việc của ngày với "Thêm sự kiện", "Thêm task". Bấm sự kiện: xem, sửa, xóa có xác nhận. Bấm task: sang trang Task mở hộp sửa, Back về đúng kiểu xem và ngày. Điện thoại: ô ghi số việc, danh sách của ngày chọn ở dưới. Kiểu xem Tháng, Tuần, Ngày (nhớ trên máy): Tuần và Ngày là lưới giờ có hàng "Cả ngày", mở từ 07:00; việc cùng giờ xếp chồng; bấm chỗ trống chọn tạo sự kiện hoặc task đúng giờ; điện thoại xem Tuần bằng hàng 7 ngày, giờ của ngày chọn ở dưới |
| Chuông "Nhắc việc" | Đầu mọi trang sau đăng nhập | Nhắc chưa xem, mỗi nhắc có "Đã xem" và "Hoãn 10 phút"; Esc hoặc bấm ra ngoài thì đóng |
| Task | Mục "Task" trên thanh điều hướng | Bảng chín cột có sẵn như database Notion cùng cột riêng, trừ cột đang ẩn, bấm ô để sửa (Enter lưu, Esc bỏ), nút "New", xóa có xác nhận; điện thoại là danh sách thẻ, bấm thẻ mở hộp sửa các cột đang hiện. Bấm tiêu đề cột (trừ Task name) mở hộp của cột: ẩn hoặc hiện; cột chọn thì sửa giá trị (thêm, đổi tên, màu, lên xuống, dấu "Xong" của Status, xóa kèm chọn thay thế); cột riêng thì đổi tên, xóa có ghi số task đang có giá trị. Nút "Cột" (mọi cỡ màn) liệt kê các cột với ô "Hiện" và thêm cột riêng theo bảy kiểu. Cột ẩn không hiện ở bảng, thẻ, hộp sửa; chung mọi máy. Ô link mở tab mới, nút "Sửa" bên cạnh. Mỗi thao tác lưu ngay |

Máy tính: thanh bên trái 232px có logo, các mục chính, tài khoản ở cuối. Điện thoại (dưới 720px): thanh tab cố định ở đáy (Chi tiêu, Task, Sách, Lịch, Tài khoản; Danh mục và Mục tiêu là tab trong trang Chi tiêu), nút "Thêm khoản" là nút nổi tròn góc phải dưới, cao 56px. Hộp thoại chồng tối đa một tầng.

→ Mockup tham khảo: `mockups/key-dashboard.html` (tổng quan, hộp thoại ghi khoản, các trạng thái, sáng/tối, máy tính/điện thoại). Spine thắng khi mâu thuẫn.

## Voice and Tone

Ngắn, ấm, xưng "bạn", nói việc cần làm chứ không giảng giải. Không emoji, không dấu chấm than, không "vui lòng".

| Nên | Không nên |
|---|---|
| "Chưa có khoản nào trong tháng này." | "Hiện tại không có dữ liệu để hiển thị!" |
| "Số tiền phải lớn hơn 0." | "Lỗi: giá trị không hợp lệ." |
| "Đã ghi khoản chi 50.000 ₫." | "Thao tác thành công 🎉" |
| "Xóa khoản này? Không khôi phục được." | "Bạn có chắc chắn muốn xóa không?" |
| "Không tải được dữ liệu. Thử lại" | "Đã xảy ra lỗi hệ thống." |
| "Đã có danh mục tên "Ăn uống"." | "Trùng lặp." |

Số tiền: `1.250.000 ₫`. Chênh lệch có dấu: `+9.850.000 ₫`, `-5.000 ₫`. Ngày hiển thị `02/12/2026`, dữ liệu gửi đi `2026-12-02`. Tháng: "Tháng 12/2026".

## Component Patterns

Hành vi. Hình ảnh nằm ở `DESIGN.md#components`.

| Thành phần | Dùng ở | Quy tắc hành vi |
|---|---|---|
| Thanh chọn tháng | Tổng quan | Nút trước, tên tháng, nút sau. Giữ tháng đang xem khi ghi, sửa, xóa. Mở trang luôn là tháng hiện tại. Phím mũi tên trái và phải đổi tháng khi thanh có focus. |
| Thẻ tổng | Tổng quan | Tổng thu, Tổng chi, Chênh lệch (thu − chi), Tiết kiệm (gửi − rút) kèm % thu nhập khi có thu, luôn theo thứ tự đó. Số đổi ngay sau mỗi thao tác. |
| Danh sách theo danh mục | Tổng quan | Hai khối "Chi theo danh mục" và "Thu theo danh mục", danh mục lớn ở trên, mỗi dòng có tên, số tiền, phần trăm và thanh tỷ lệ. Khối không có dữ liệu thì ẩn. |
| Dòng khoản | Tổng quan | Mới nhất ở trên. Máy tính: hover hoặc focus hiện Sửa và Xóa. Điện thoại: menu ba chấm. Bấm vào dòng mở hộp thoại sửa. |
| Hộp thoại ghi/sửa khoản | Toàn cục | Trường theo thứ tự: Loại (Chi mặc định; Chi, Thu, Gửi tiết kiệm, Rút tiết kiệm), Số tiền (focus sẵn), Danh mục, Ngày (mặc định hôm nay), Ghi chú. Enter gửi, Esc đóng. Lưu thành công thì đóng và hiện thông báo ngắn; nút "Lưu và thêm tiếp" giữ hộp mở, xóa số tiền và ghi chú. |
| Xóa khoản | Dòng khoản | Bước xác nhận ngay trong dòng hoặc hộp nhỏ: "Xóa khoản này? Không khôi phục được." với Xóa (nguy hiểm) và Hủy. Hủy là mặc định khi nhấn Esc. |
| Danh mục | Tab Danh mục | Ô "Tên danh mục mới" + nút Tạo ở đầu. Mỗi dòng: tên, huy hiệu "Đã lưu trữ" nếu có, nút Đổi tên (sửa tại chỗ, Enter lưu, Esc hủy), nút Lưu trữ hoặc Bỏ lưu trữ. Danh mục lưu trữ nằm cuối, màu chữ phụ. |
| Ô chọn danh mục | Hộp thoại khoản | Chỉ danh mục chưa lưu trữ; khi sửa khoản đã thuộc danh mục lưu trữ thì giữ danh mục đó, kèm huy hiệu. Có lối tắt "Tạo danh mục mới" ở cuối danh sách. |

## State Patterns

| Trạng thái | Bề mặt | Cách xử lý |
|---|---|---|
| Đang tải lần đầu | Tổng quan | Khung xương (skeleton) cho bốn thẻ và vài dòng; không hiện số 0 giả. |
| Đang tải khi đổi tháng | Tổng quan | Giữ nội dung cũ mờ 60% cùng thanh tiến trình mảnh trên đầu; thay khi có dữ liệu. |
| Tháng chưa có khoản | Tổng quan | Bốn thẻ hiện 0 ₫ (chênh lệch màu chữ phụ), khối danh mục ẩn, giữa trang: "Chưa có khoản nào trong tháng này." và nút "Thêm khoản". |
| Chưa có danh mục | Hộp thoại khoản | Ô chọn danh mục hiện "Chưa có danh mục. Tạo danh mục đầu tiên" dẫn vào ô tạo danh mục nhanh ngay trong hộp. |
| Lỗi nhập liệu | Hộp thoại, tạo danh mục | Dòng lỗi dưới đúng trường, vùng thông báo `aria-live`, focus nhảy tới trường lỗi đầu tiên; dữ liệu đã nhập được giữ. |
| Lỗi tải | Tổng quan | Băng báo lỗi trên đầu nội dung: "Không tải được dữ liệu." + nút "Thử lại"; số cũ (nếu có) giữ nguyên, mờ. |
| Khoản không còn | Sửa hoặc xóa | Thông báo: "Khoản này không còn nữa. Danh sách đã được nạp lại." và danh sách nạp lại. |
| Hết phiên | Mọi nơi | Tự làm mới một lần; nếu vẫn hết hạn thì về màn Đăng nhập với "Phiên đã hết hạn, hãy đăng nhập lại." |
| Mất mạng | Mọi nơi | Băng "Không có kết nối. Thay đổi chưa được lưu." Nút gửi tắt cho tới khi có lại. |
| Đăng nhập bị từ chối | Đăng nhập | "Tài khoản này không được phép truy cập." (403) và nút đăng nhập lại. |

## Interaction Primitives

- Một hành động chính mỗi màn hình; hành động phá hủy luôn có bước xác nhận.
- Sau khi lưu thành công, hộp thoại đóng và thông báo ngắn (toast) hiện 4 giây ở góc dưới, có thể đóng. Thông báo không chặn thao tác.
- Phím tắt máy tính: `n` mở "Thêm khoản", `←`/`→` đổi tháng, `Esc` đóng hộp, `Enter` gửi form. Phím tắt tắt khi đang gõ trong ô nhập.
- Phản hồi nhanh: nút gửi hiện trạng thái đang gửi và khóa trong lúc chờ; không gửi hai lần.
- Số tiền nhập: chấp nhận dấu chấm hoặc dấu phẩy thập phân và tự định dạng nghìn khi rời ô; trên điện thoại mở bàn phím số.
- Không dùng hộp thoại của trình duyệt (`alert`, `confirm`).

## Accessibility Floor

Chỉ mức dễ đọc cơ bản (chưa theo chuẩn WCAG chính thức):

- Tương phản chữ thường đạt 4.5 trở lên, đã tính trong `DESIGN.md#colors`.
- Mọi ô nhập có nhãn thấy được; mọi nút chỉ có biểu tượng có tên truy cập.
- Vòng focus hiển thị rõ cho mọi phần tử tương tác; thứ tự Tab theo thứ tự đọc; hộp thoại giữ focus bên trong và trả về nút mở khi đóng.
- Thu và chi không chỉ phân biệt bằng màu: luôn có chữ và dấu.
- Mục chạm trên điện thoại cao tối thiểu 44px.
- Tôn trọng `prefers-reduced-motion`: bỏ chuyển động ngoài đổi mờ.

## Key Flows

**Chi, ghi một khoản chi (UJ-1 "Ghi chi tiêu")** — Thắng vừa ăn phở xong và muốn ghi lại.
1. Mở ThangHub, đã đăng nhập, thấy Tổng quan tháng này.
2. Bấm "Thêm khoản" (hoặc `n`); hộp mở với Loại = Chi, focus ở Số tiền.
3. Gõ `50000`, chọn danh mục "Ăn uống", thêm ghi chú "phở"; ngày đã là hôm nay.
4. Bấm "Ghi khoản" (hoặc Enter). Hộp đóng, toast "Đã ghi khoản chi 50.000 ₫."
5. Climax: thẻ Tổng chi và dòng "Ăn uống" đổi ngay, khoản mới nằm đầu danh sách.
- Lỗi: số tiền 0 hoặc bỏ trống → dòng lỗi dưới ô, focus ở ô đó, dữ liệu giữ nguyên.

**Xem tháng và so sánh (UJ-1)** — Cuối tháng Thắng muốn biết tiền đi đâu.
1. Ở Tổng quan, xem bốn thẻ tổng và khối "Chi theo danh mục".
2. Bấm nút tháng trước để so với tháng 11; số và danh sách đổi theo, tên tháng đổi.
3. Climax: nhìn thanh tỷ lệ biết ngay danh mục nào tốn nhất.
- Trống: tháng chưa có khoản hiện trạng thái trống với nút "Thêm khoản".

**Sửa nhầm** — Thắng gõ nhầm 50.000 thành 500.000.
1. Tìm dòng khoản, bấm Sửa (hoặc bấm vào dòng).
2. Đổi số tiền, Lưu.
3. Climax: tổng tháng và tỷ lệ danh mục cập nhật đúng; toast "Đã lưu thay đổi."
- Lỗi: khoản đã bị xóa ở nơi khác → "Khoản này không còn nữa. Danh sách đã được nạp lại."

**Xóa một khoản** — Xóa khoản ghi trùng.
1. Bấm Xóa ở dòng khoản.
2. Thấy "Xóa khoản này? Không khôi phục được." chọn Xóa; hoặc Hủy để giữ.
3. Climax: dòng biến mất, tổng tháng giảm đúng số tiền.

**Dọn danh mục** — Thắng muốn đổi tên "Ăn uống" và ẩn danh mục không dùng.
1. Vào tab Danh mục.
2. Đổi tên tại chỗ rồi Enter; các khoản cũ và dashboard hiện tên mới.
3. Bấm "Lưu trữ" ở danh mục không dùng; nó xuống cuối với huy hiệu "Đã lưu trữ", không còn trong ô chọn nhưng khoản cũ vẫn tính trong tổng.
- Lỗi: tên trống hoặc trùng → dòng lỗi dưới ô, giữ chế độ sửa.

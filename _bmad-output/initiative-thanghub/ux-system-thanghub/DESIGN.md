---
name: ThangHub
description: Giao diện gọn và thân thiện cho ứng dụng quản lý cá nhân một người dùng. Nền sáng hoặc tối theo máy, một màu nhấn tím, bo góc tròn, số tiền dùng chữ số đều chiều rộng. React với component nền dựng trên MUI (frontend/src/shared/ui), theme theo các token dưới đây.
status: final
colors:
  # Light
  canvas: '#F7F5FD'
  surface: '#FFFFFF'
  border: '#E8E3F6'
  field-border: '#8A82A8'
  ink: '#221C38'
  ink-muted: '#625B7A'
  primary: '#6D3FD1'
  primary-foreground: '#FFFFFF'
  primary-tint: '#EEE8FD'
  income: '#047857'
  income-tint: '#E8F6EF'
  expense: '#B91C1C'
  expense-tint: '#FDECEC'
  focus-ring: '#6D3FD1'
  # Dark
  canvas-dark: '#110E1A'
  surface-dark: '#1B1727'
  border-dark: '#312A45'
  field-border-dark: '#756B98'
  ink-dark: '#EEEAF8'
  ink-muted-dark: '#A9A1C0'
  primary-dark: '#B79CFF'
  primary-foreground-dark: '#1C1033'
  primary-tint-dark: '#2A2142'
  income-dark: '#34D399'
  income-tint-dark: '#10291F'
  expense-dark: '#F87171'
  expense-tint-dark: '#33181A'
  focus-ring-dark: '#B79CFF'
typography:
  # Phông hệ thống: hiển thị tiếng Việt có dấu đẹp, không tải phông ngoài.
  display:
    fontFamily: 'ui-sans-serif, system-ui, -apple-system, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif'
    fontSize: 28px
    fontWeight: '650'
    lineHeight: '1.2'
    letterSpacing: -0.01em
  title:
    fontFamily: 'ui-sans-serif, system-ui, -apple-system, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif'
    fontSize: 18px
    fontWeight: '600'
    lineHeight: '1.3'
  body:
    fontFamily: 'ui-sans-serif, system-ui, -apple-system, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif'
    fontSize: 15px
    fontWeight: '400'
    lineHeight: '1.5'
  label:
    fontFamily: 'ui-sans-serif, system-ui, -apple-system, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif'
    fontSize: 13px
    fontWeight: '500'
    lineHeight: '1.4'
  caption:
    fontFamily: 'ui-sans-serif, system-ui, -apple-system, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif'
    fontSize: 12px
    fontWeight: '400'
    lineHeight: '1.4'
  money:
    fontFamily: 'ui-sans-serif, system-ui, -apple-system, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif'
    fontSize: 15px
    fontWeight: '600'
    lineHeight: '1.4'
    fontFeatureSettings: '"tnum"'
  money-hero:
    fontFamily: 'ui-sans-serif, system-ui, -apple-system, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif'
    fontSize: 28px
    fontWeight: '650'
    lineHeight: '1.15'
    fontFeatureSettings: '"tnum"'
rounded:
  sm: 10px
  md: 12px
  lg: 18px
  full: 9999px
spacing:
  '1': 4px
  '2': 8px
  '3': 12px
  '4': 16px
  '5': 24px
  '6': 32px
  '7': 48px
  sidebar: 232px
  content-max: 960px
  touch-target: 44px
components:
  page:
    background: '{colors.canvas}'
    foreground: '{colors.ink}'
  card:
    background: '{colors.surface}'
    border: '1px solid {colors.border}'
    radius: '{rounded.lg}'
    padding: '{spacing.4}'
  button-primary:
    background: '{colors.primary}'
    foreground: '{colors.primary-foreground}'
    radius: '{rounded.full}'
    height: '36px'
    height-touch: '{spacing.touch-target}'
    padding: '0 {spacing.4}'
  button-secondary:
    background: '{colors.surface}'
    foreground: '{colors.ink}'
    border: '1px solid {colors.border}'
    radius: '{rounded.full}'
    height: '36px'
  button-ghost:
    background: 'transparent'
    foreground: '{colors.ink-muted}'
    radius: '{rounded.full}'
    height: '32px'
  button-danger:
    background: '{colors.expense}'
    foreground: '{colors.primary-foreground}'
    radius: '{rounded.full}'
    height: '36px'
  input:
    background: '{colors.surface}'
    foreground: '{colors.ink}'
    border: '1px solid {colors.field-border}'
    radius: '{rounded.md}'
    height: '36px'
    height-touch: '{spacing.touch-target}'
  stat-card:
    background: '{colors.surface}'
    border: '1px solid {colors.border}'
    radius: '{rounded.lg}'
    padding: '{spacing.4}'
  badge-income:
    background: '{colors.income-tint}'
    foreground: '{colors.income}'
    radius: '{rounded.full}'
  badge-expense:
    background: '{colors.expense-tint}'
    foreground: '{colors.expense}'
    radius: '{rounded.full}'
  badge-archived:
    background: '{colors.primary-tint}'
    foreground: '{colors.ink-muted}'
    radius: '{rounded.full}'
  category-bar-track:
    background: '{colors.primary-tint}'
    radius: '{rounded.full}'
    height: '8px'
  category-bar-fill-expense:
    background: '{colors.expense}'
  category-bar-fill-income:
    background: '{colors.income}'
  entry-row:
    background: 'transparent'
    border-bottom: '1px solid {colors.border}'
    padding: '{spacing.3} {spacing.2}'
  dialog:
    background: '{colors.surface}'
    border: '1px solid {colors.border}'
    radius: '{rounded.lg}'
    padding: '{spacing.5}'
---

## Brand & Style

ThangHub là công cụ cá nhân dùng hằng ngày, một người dùng, tiếng Việt. Giao diện gọn và thân thiện: nền tím rất nhạt, nhiều khoảng thở, góc bo tròn, bóng đổ nhẹ dưới thẻ, một màu nhấn tím duy nhất cho hành động chính. Tím không trùng nghĩa với màu thu, chi và cảnh báo. Mục tiêu là mở ra, nhìn một giây là biết tháng này thu chi ra sao, ghi một khoản trong vài chục giây. Không trang trí, không minh họa phô trương, không gradient.

Hệ thống mở rộng được cho các module sau (task, sách, lịch): chúng dùng chung khung điều hướng, thẻ, nút, ô nhập và bảng màu này, chỉ thêm thành phần riêng khi lặp lại ở màn hình thật.

## Colors

Màu có việc rõ ràng; nơi nào không có việc thì dùng trung tính.

- **`{colors.canvas}` và `{colors.surface}`:** canvas là nền trang, surface là nền thẻ, ô nhập, hộp thoại. Thẻ nổi lên nhờ viền `{colors.border}` và một bóng rất nhẹ.
- **`{colors.ink}` và `{colors.ink-muted}`:** chữ chính và chữ phụ. Chữ phụ dùng cho nhãn, ngày, ghi chú; luôn đạt tương phản 4.5 trở lên trên nền của nó.
- **`{colors.primary}`:** chỉ cho hành động chính (nút "Thêm khoản"), mục điều hướng đang chọn, liên kết và vòng focus. Không dùng làm màu trang trí.
- **`{colors.income}` và `{colors.expense}`:** chỉ để chỉ tiền thu (xanh lục) và tiền chi (đỏ). Luôn đi kèm nhãn chữ "Thu" hoặc "Chi" và dấu của số, không bao giờ truyền đạt thu chi chỉ bằng màu. Đỏ không dùng cho lỗi nhập liệu thường (lỗi dùng chữ `{colors.expense}` kèm biểu tượng và câu giải thích), nên không nhầm với "chi".
- **Chế độ tối:** các token `*-dark` thay cho bản sáng, bật theo cài đặt hệ thống (`prefers-color-scheme`). Sáng nhạt hơn màu nhấn trên nền tối để giữ tương phản.

Tương phản đã tính cho các cặp chính: chữ chính trên surface 16.26 (sáng) và 14.82 (tối); chữ phụ 6.37 và 7.13; chữ trên nút chính 6.4 và 7.87; thu trên surface 5.48 và 9.11; chi trên surface 6.47 và 6.33.

## Typography

Phông hệ thống để có tiếng Việt có dấu đẹp, nhanh, không tải phông ngoài. `display` cho số tổng lớn và tiêu đề trang, `title` cho tiêu đề thẻ, `body` cho nội dung, `label` cho nhãn ô nhập và nút, `caption` cho ngày và chú thích. Mọi số tiền dùng `money` hoặc `money-hero` với chữ số đều chiều rộng (`tnum`) để các cột thẳng hàng. Số tiền viết kiểu Việt: dấu chấm phân cách hàng nghìn, kèm "₫" sau số, ví dụ `1.250.000 ₫`.

## Layout & Spacing

Bước cơ bản 4px. Máy tính: thanh bên trái rộng `{spacing.sidebar}`, nội dung ở giữa tối đa `{spacing.content-max}`, lề 24 đến 32px. Điện thoại (dưới 720px): thanh bên thành thanh tab dưới cùng, nội dung một cột, lề 16px. Khoảng cách giữa các thẻ 16px, trong thẻ 16px. Mục chạm trên điện thoại cao tối thiểu `{spacing.touch-target}`.

## Elevation & Depth

Nhẹ. Thẻ có viền mảnh và một bóng rất nhạt (`--shadow`). Hộp thoại và ngăn kéo có thêm lớp phủ mờ phía sau (scrim) và bóng đậm hơn để tách khỏi trang. Không thêm mức bóng nào khác.

## Shapes

Nút và mục điều hướng dạng viên thuốc (`{rounded.full}`), ô nhập `{rounded.md}`, thẻ và hộp thoại `{rounded.lg}`, huy hiệu và thanh tỷ lệ `{rounded.full}`. Không dùng góc nhọn lẫn góc tròn lớn trong cùng một khối.

## Components

- **Nút chính (`button-primary`):** một nút chính trên mỗi màn hình ("Thêm khoản"). Cao 36px máy tính, 44px điện thoại. Trạng thái: hover tối hơn một nấc, focus có vòng `{colors.focus-ring}` 2px cách 2px, disabled mờ 50%, đang gửi hiện vòng xoay và khóa nút.
- **Nút phụ, nút ghost, nút nguy hiểm:** phụ cho hành động bình thường (Hủy, Sửa), ghost cho hành động nhỏ trong dòng, nguy hiểm (`{colors.expense}`) chỉ cho bước xác nhận xóa.
- **Ô nhập (`input`):** nhãn luôn ở trên ô, không dùng placeholder thay nhãn. Lỗi: viền và dòng chữ `{colors.expense}` bên dưới kèm biểu tượng, nêu đúng trường và cách sửa.
- **Thẻ số tổng (`stat-card`):** nhãn `caption`, số `money-hero`. Bốn thẻ, hai cột (điện thoại một cột): Tổng thu, Tổng chi, Chênh lệch, Tiết kiệm (gửi − rút; màu chữ thường, bằng 0 màu chữ phụ, dòng phụ là % thu nhập). Chênh lệch dương hiện `+` và màu thu, âm hiện `-` và màu chi, bằng 0 hiện màu chữ phụ.
- **Thanh tỷ lệ danh mục (`category-bar-*`):** dưới mỗi danh mục một thanh 8px thể hiện phần trăm trong tổng cùng loại; số tiền và phần trăm bằng chữ ở bên cạnh để không phụ thuộc màu.
- **Dòng khoản (`entry-row`):** ngày, huy hiệu Thu/Chi/Gửi/Rút, danh mục, ghi chú (cắt gọn một dòng), số tiền căn phải. Hành động Sửa và Xóa hiện khi hover hoặc focus trên máy tính, luôn hiện trong menu ba chấm trên điện thoại.
- **Huy hiệu (`badge-*`):** Thu, Chi, Gửi và Rút (tiết kiệm, cùng kiểu trung tính), "Đã lưu trữ"; chữ luôn có, màu chỉ củng cố.
- **Huy hiệu giá trị cột chọn (task):** chữ trên nền nhạt cùng màu, sáu màu xám, tím, lam, lục, hổ phách, hồng (token `opt*` trong `frontend/src/shared/theme/tokens.ts`, có bản sáng và tối). Không dùng đỏ; tên giá trị luôn hiện.
- **Hộp thoại (`dialog`):** ghi và sửa khoản. Máy tính: hộp giữa màn hình rộng 480px. Điện thoại: ngăn kéo từ dưới lên chiếm tối đa 90% chiều cao.

## Do's and Don'ts

**Nên**
- Dùng đúng một nút chính mỗi màn hình.
- Luôn kèm chữ (Thu/Chi, dấu +/-) bên cạnh màu thu chi.
- Dùng chữ số đều chiều rộng cho mọi cột số tiền và căn phải.
- Giữ khoảng thở: ít nhất 16px giữa các thẻ.

**Không nên**
- Không dùng gradient, bóng đổ ngoài hai mức đã nêu, hay màu nhấn thứ hai.
- Không dùng màu đỏ cho thứ không phải khoản chi hoặc hành động xóa.
- Không truyền đạt thông tin chỉ bằng màu.
- Không thêm biểu đồ tròn hay thanh động cho đẹp; chỉ thanh tỷ lệ phục vụ việc so sánh danh mục.

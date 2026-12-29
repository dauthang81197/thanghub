/**
 * Nội dung trang /documentation: danh sách chức năng của ThangHub.
 *
 * QUY ƯỚC: khi làm xong một chức năng, thêm hoặc sửa mục tương ứng ở đây (đổi `status`
 * từ "soon" sang "done", viết cách dùng). Trang /documentation (DocumentationPage.tsx) đọc thẳng từ file này.
 */
export type Feature = {
  title: string;
  /** Một hai câu: chức năng này cho chủ dự án làm được gì. */
  summary: string;
  /** Các bước hoặc lưu ý cách dùng, mỗi phần tử một dòng. */
  howTo?: string[];
  /** Story trong cây ticket đã làm ra nó, ví dụ "2.1". */
  story?: string;
};

export type Section = {
  id: string;
  title: string;
  /** done = đã dùng được, soon = đã lên kế hoạch, chưa làm. */
  status: "done" | "soon";
  intro?: string;
  features: Feature[];
};

export const DOCUMENTATION: Section[] = [
  {
    id: "dang-nhap",
    title: "Đăng nhập và tài khoản",
    status: "done",
    intro: "ThangHub là app một người dùng: chỉ tài khoản Google của chủ dự án vào được.",
    features: [
      {
        title: "Đăng nhập bằng Google",
        summary: "Đăng nhập một lần bằng tài khoản Google; phiên tự làm mới nên không phải đăng nhập lại liên tục.",
        howTo: [
          "Mở app, bấm \"Đăng nhập bằng Google\".",
          "Tài khoản không nằm trong danh sách cho phép sẽ bị từ chối (\"Tài khoản này không được phép truy cập\").",
        ],
        story: "1.1",
      },
      {
        title: "Đăng xuất",
        summary: "Kết thúc phiên trên thiết bị đang dùng.",
        howTo: ["Máy tính: bấm \"Đăng xuất\" cuối thanh bên.", "Điện thoại: tab \"Tài khoản\", rồi \"Đăng xuất\"."],
        story: "1.1",
      },
    ],
  },
  {
    id: "chi-tieu",
    title: "Quản lý chi tiêu",
    status: "done",
    intro: "Ghi thu chi, xem tổng theo tháng và theo danh mục. Tiền tính bằng VND, ngày theo giờ Việt Nam.",
    features: [
      {
        title: "Ghi một khoản thu hoặc chi",
        summary: "Ghi loại (Chi, Thu, Gửi tiết kiệm hoặc Rút tiết kiệm), số tiền, danh mục, ngày và ghi chú.",
        howTo: [
          "Bấm \"Thêm khoản\" hoặc phím `n` (khi không đang gõ).",
          "Nhập số tiền (dưới ô hiện số đã tách hàng nghìn), chọn danh mục; để trống ngày là hôm nay.",
          "Đã nhập dở mà bấm ra ngoài hộp hoặc `Esc` thì app hỏi lại trước khi bỏ.",
          "\"Ghi khoản\" để lưu và đóng; \"Lưu và thêm tiếp\" để ghi khoản kế mà không đóng hộp.",
        ],
        story: "2.1",
      },
      {
        title: "Dashboard theo tháng",
        summary: "Màn Chi tiêu là một trang: số dư, nên tiêu thế nào, tiến độ tiết kiệm, câu hỏi gợi ý, rồi tổng thu, chi, chênh lệch, tiết kiệm, \"Tốn tiền nhất\" và danh sách khoản của tháng.",
        howTo: [
          "Mở app là thấy tháng hiện tại; dùng ‹ › (hoặc phím mũi tên khi thanh tháng đang được chọn) để đổi tháng.",
          "\"Tốn tiền nhất\" hiện 5 danh mục chi lớn nhất kèm phần trăm; còn nữa thì bấm \"Xem tất cả\".",
        ],
        story: "2.2",
      },
      {
        title: "Sửa và xóa khoản",
        summary: "Sửa số tiền, danh mục, ngày, ghi chú của khoản đã ghi; xóa khoản ghi nhầm.",
        howTo: [
          "Trên dòng khoản, bấm \"Sửa\" để mở hộp sửa.",
          "\"Xóa\" cần xác nhận và không khôi phục được; tổng của tháng tự đúng lại.",
        ],
        story: "2.3",
      },
      {
        title: "Gửi và rút tiết kiệm",
        summary: "Tiền chuyển vào hay rút khỏi tiết kiệm là loại khoản riêng: không tính vào thu, chi, ngân sách, dự báo hay cảnh báo.",
        howTo: [
          "Chọn loại \"Gửi tiết kiệm\" hoặc \"Rút tiết kiệm\" khi thêm khoản, hoặc nhắn trợ lý chat \"gửi tiết kiệm 1tr\". Số tiền luôn nhập số dương.",
          "\"Chênh lệch\" vẫn là thu trừ chi. Không liên kết với mục tiêu tiết kiệm.",
        ],
      },
      {
        title: "Nhập từ Excel",
        summary: "Đưa các giao dịch trong sổ Excel (.xlsx) vào app, xem trước rồi mới ghi.",
        howTo: [
          "Cuối màn Chi tiêu, bấm \"Nhập Excel\" và chọn file. Cần sheet \"Giao dịch\" với các cột Ngày, Loại (Thu hoặc Chi), Danh mục, Số tiền, Ghi chú. Tối đa 2 MB, 5000 dòng; file không được lưu lại.",
          "\"Chi\" với danh mục \"Tiết kiệm\" thành gửi tiết kiệm; số âm thành rút. Danh mục chưa có thì được tạo.",
          "Xem trước cho biết số khoản mới, khoản đã có, dòng lỗi và tổng từng tháng. Bấm \"Nhập\" mới ghi; chưa có nút hoàn tác cả lần nhập.",
          "Nhập lại cùng file không bị nhân đôi. Khoản giống nhau về ngày, loại, danh mục, số tiền và ghi chú coi là đã có.",
        ],
      },
      {
        title: "Xuất Excel và sao lưu",
        summary: "Tạo file Excel từ dữ liệu trong app: giao dịch, tổng hợp theo tháng, chi theo danh mục, kế hoạch và quỹ dự phòng. Server tự sao lưu lên Cloudflare R2 sau khi dữ liệu đổi.",
        howTo: [
          "Cuối màn Chi tiêu, bấm \"Xuất Excel\": tải file hiện tại, \"Sao lưu ngay\", hoặc tải lại bản của một ngày.",
          "Server kiểm tra 5 phút một lần; dữ liệu đổi thì ghi bản của hôm nay (bản sau trong ngày ghi đè), giữ 30 ngày có sao lưu gần nhất. Không còn khoản nào thì không ghi đè bản cũ.",
          "File là số đã tính sẵn, không có công thức hay biểu đồ của sổ gốc, và không cập nhật file trên máy bạn.",
          "Khôi phục: \"Nhập Excel\" lấy lại giao dịch (tối đa 5000 dòng, khoản đã có không bị nhân đôi); \"Điền từ Excel\" ở trang kế hoạch lấy lại giả định. Khoản phải trả và danh mục loại trừ nhập tay.",
          "File không gồm ngân sách, mục tiêu, task, lịch, sách. Cần các biến R2_* trên máy chủ; thiếu thì vẫn tải được file hiện tại.",
        ],
      },
      {
        title: "Số dư hiện tại",
        summary: "Thẻ đầu màn Chi tiêu: tổng tiền đang có hôm nay, trong đó tiết kiệm bao nhiêu, ngoài tiết kiệm bao nhiêu. Không phụ thuộc tháng đang xem.",
        howTo: [
          "Cần có kế hoạch: mốc là \"Ngày ghi nhận\", \"Tổng tiền trong tài khoản\" và \"Tiền tiết kiệm\" trong đó.",
          "Tổng tiền = mốc + thu − chi sau ngày ghi nhận đến hôm nay, mọi danh mục chi đều trừ. Gửi hoặc rút tiết kiệm chỉ chuyển giữa hai phần.",
          "Khoản ghi đúng ngày ghi nhận được coi là đã nằm trong mốc.",
          "Lệch với ngân hàng thì bấm \"Sửa mốc\", rồi \"Sửa giả định\": nhập số đang có và đổi ngày ghi nhận.",
        ],
      },
      {
        title: "Nên tiêu thế nào và hỏi trợ lý",
        summary: "Dưới số dư: hôm nay chi đã vượt mức chưa, mỗi ngày còn lại nên giữ bao nhiêu (theo kế hoạch), tiến độ quỹ dự phòng và mục tiêu tiết kiệm.",
        howTo: [
          "Bấm một câu hỏi ở \"Hỏi trợ lý\" để mở chat với câu đó điền sẵn; sửa nếu muốn rồi gửi.",
          "Muốn so sánh nhiều tháng thì hỏi trợ lý; app không còn bảng và biểu đồ nhiều tháng.",
        ],
      },
      {
        title: "Kế hoạch tiết kiệm, quỹ dự phòng, dự báo đến Tết",
        summary: "\"Kế hoạch chi tiết\" ở cuối màn Chi tiêu: từ một bộ giả định (lương, ngày lương, tiền nhà, tỷ lệ tiết kiệm, mức chi mỗi ngày, số dư, thưởng, chi Tết) và các khoản đã ghi, app tính trần chi mỗi ngày, tiền còn tiêu đến lương, từng kỳ lương đến Tết và quỹ dự phòng.",
        howTo: [
          "Lần đầu: \"Điền từ Excel\" đọc giả định từ các sheet \"Kế hoạch tiết kiệm\", \"Quỹ dự phòng\", \"Dự báo đến Tết\" theo nhãn ở cột A, hoặc \"Nhập tay\". Xem lại rồi \"Lưu\"; ô không đọc được sẽ được liệt kê. File không được lưu lại.",
          "Khoản phải trả và danh mục \"Không tính vào chi sinh hoạt\" (mặc định Tiền nhà) chọn trong \"Sửa giả định\". Gửi tiết kiệm không tính là chi.",
          "Tiết kiệm hiện có = tiết kiệm ở ngày ghi số dư, cộng khoản gửi và trừ khoản rút ghi sau ngày đó đến hôm nay. Khi số dư lệch ngân hàng, sửa số và ngày ghi.",
          "\"Còn tiêu đến ngày lương\" tính theo số dư đã ghi, trừ khoản chưa trả có hạn trước ngày lương kế (hoặc không có hạn).",
          "Quỹ dự phòng chiếu 12 kỳ lương tới, có và không có thưởng tháng 13. Chat đọc được kế hoạch để tư vấn nhưng chưa sửa được.",
        ],
      },
      {
        title: "Quản lý danh mục",
        summary: "Tự tạo danh mục từ đầu (không có sẵn), đổi tên và lưu trữ.",
        howTo: [
          "Nhắn trợ lý, ví dụ \"tạo danh mục Ăn uống\"; ghi khoản qua chat cũng tự tạo danh mục mới.",
          "Chưa có danh mục nào mà ghi tay thì hộp \"Thêm khoản\" có nút \"Tạo danh mục đầu tiên\".",
          "Đổi tên: khoản cũ và dashboard hiện tên mới.",
          "Lưu trữ: không còn trong lựa chọn khi ghi khoản mới, nhưng khoản cũ vẫn giữ và vẫn tính tổng. \"Bỏ lưu trữ\" để dùng lại. Danh mục không xóa được.",
        ],
        story: "2.3",
      },
      {
        title: "Che số liệu lương",
        summary: "Lương và các số suy ra được lương được che sẵn; mở bằng mã PIN.",
        howTo: [
          "Ở màn \"Chi tiêu\", bấm nút con mắt rồi nhập mã PIN. Bấm lần nữa để che.",
          "Khi che: số dư hiện tại, tổng thu, chênh lệch, tỷ lệ tiết kiệm, khoản thu, trần chi theo kế hoạch, thẻ \"Nên tiêu thế nào\", quỹ dự phòng và cả trang kế hoạch. Tiền chi vẫn hiện.",
          "Nhập, Xuất Excel và mở trợ lý chat cũng hỏi mã.",
          "Tự che khi tải lại trang, chuyển sang màn khác, đổi tab hay ứng dụng, hoặc 5 phút không thao tác. Sai mã 5 lần phải đợi 5 phút.",
          "Chỉ che mắt người xung quanh, không phải mã hóa dữ liệu. Mã đặt ở cấu hình máy chủ (EXPENSE_PIN).",
        ],
      },
      {
        title: "Trợ lý chat",
        summary: "Nhắn một câu hoặc chụp bill: trợ lý AI (Claude) thêm, sửa, xóa, tra cứu và phân tích chi tiêu. Mọi thay đổi chờ bạn xác nhận.",
        howTo: [
          "Ở bất kỳ màn nào, bấm nút chat tròn ở góc. Nhắn ví dụ \"ăn phở 45k\", \"sửa khoản phở hôm qua thành 50k\", \"đặt ngân sách ăn uống 3tr\", \"tháng này ăn uống hết bao nhiêu\", hoặc bấm \"Chụp bill\" / \"Chọn ảnh\".",
          "Bấm Enter là gửi (Shift+Enter xuống dòng), ô nhập xóa ngay. Gửi lỗi thì nội dung và ảnh quay lại ô nhập để gửi lại.",
          "Thêm, sửa, xóa hiện thành thẻ xem trước (giá trị cũ và mới). Chưa có gì đổi cho tới khi bấm \"Xác nhận\"; nhiều thay đổi trong một tin xác nhận một lần. Dữ liệu đã đổi từ lúc xem trước thì thẻ báo lại và không ghi.",
          "Làm được: khoản thu chi, danh mục (tạo, đổi tên, lưu trữ), ngân sách, mục tiêu thu nhập, mục tiêu tiết kiệm và tiền đã dành. Mỗi bill thành một khoản theo tổng thanh toán.",
          "Hỏi nên tiêu bao nhiêu hay kế hoạch tiết kiệm thì trợ lý đọc số dư và kế hoạch (gồm lương), gửi tới Anthropic để trả lời.",
          "Hỏi và phân tích thì trả lời ngay. Câu khó dùng SQL chỉ đọc qua tài khoản database riêng (cần DB_RO_PASSWORD trên máy chủ).",
          "Trợ lý nhớ 10 lượt gần nhất. Task xem ở mục Task, lịch và nhắc việc ở mục Lịch, sách ở mục Sách.",
          "Lịch sử chat và ảnh bill được lưu, chưa có nút xóa. Tin nhắn, ảnh và dữ liệu chi tiêu, task, lịch, sách trợ lý tra cứu được gửi tới Anthropic; API tính tiền theo lượt.",
          "Cần ANTHROPIC_API_KEY trên máy chủ; thiếu thì chat báo chưa cấu hình, phần còn lại của app vẫn chạy.",
        ],
      },
    ],
  },
  {
    id: "ngan-sach",
    title: "Ngân sách và cảnh báo",
    status: "done",
    intro: "Đặt mức chi cho cả tháng hoặc từng danh mục, và được báo khi sắp chạm hoặc vượt. Cảnh báo chỉ hiện trong app.",
    features: [
      {
        title: "Đặt ngân sách tháng và theo danh mục",
        summary: "Một mức cho cả tháng và, nếu muốn, mức riêng cho từng danh mục. Hỏi trợ lý để biết đã chi, còn lại hoặc vượt bao nhiêu.",
        howTo: [
          "Nhắn trợ lý, ví dụ \"đặt ngân sách ăn uống 3tr\" hoặc \"bỏ ngân sách cả tháng\".",
          "Mức áp dụng từ tháng nêu trở đi; các tháng trước giữ mức cũ.",
        ],
        story: "6.1",
      },
      {
        title: "Cảnh báo sắp chạm và vượt ngân sách",
        summary: "Khi chi đạt 80% mức thì báo \"Sắp chạm\"; đạt 100% thì báo \"Vượt\" kèm số tiền vượt. Cảnh báo tính lại mỗi lần mở app, nên sửa hoặc xóa khoản làm chi giảm thì cảnh báo tự biến mất.",
        howTo: [
          "Băng cảnh báo hiện đầu màn Chi tiêu khi đang xem tháng hiện tại.",
          "Bấm \"Ẩn\" để tắt một cảnh báo; cảnh báo hiện lại khi lên mức kế (từ sắp chạm lên vượt) hoặc sang tháng mới.",
          "Mục \"Chi tiêu\" trên thanh điều hướng có chấm đỏ khi còn cảnh báo chưa ẩn.",
        ],
        story: "6.1",
      },
      {
        title: "Cảnh báo theo kế hoạch tiết kiệm",
        summary: "Khi đã lưu kế hoạch: báo khi hôm nay chi vượt trần ngày hoặc vượt mức chi thường ngày, và khi nhịp chi của kỳ lương sẽ ăn vào tiết kiệm.",
        howTo: [
          "Hiện đầu màn Chi tiêu, cùng chấm đỏ; chi tiết ở \"Kế hoạch chi tiết\".",
          "\"Ẩn\" cảnh báo của ngày thì ẩn đến hết ngày; ẩn cảnh báo nhịp chi thì ẩn đến hết kỳ lương.",
        ],
      },
      {
        title: "Dự báo chi cuối tháng",
        summary: "Từ ngày thứ 5 của tháng, trợ lý cho biết dự báo chi cuối tháng theo nhịp chi đến nay (chi đến nay chia số ngày đã qua, nhân số ngày của tháng). Nếu đã đặt ngân sách cả tháng và dự báo vượt thì kèm số tiền dự báo vượt.",
        howTo: ["Hỏi trợ lý, ví dụ \"cuối tháng dự báo chi bao nhiêu\". Chỉ có cho tháng hiện tại."],
        story: "6.2",
      },
      {
        title: "Nhắc ghi chi tiêu",
        summary: "Đã từng ghi khoản nhưng 2 ngày liền (giờ Việt Nam) chưa ghi thêm thì đầu màn Chi tiêu có băng nhắc kèm nút \"Thêm khoản\". Ghi một khoản là băng biến mất.",
        howTo: ["Tính theo lúc bạn ghi, không phải ngày của khoản; không nhắc khi chưa từng ghi khoản nào."],
        story: "6.2",
      },
      {
        title: "Cảnh báo chi bất thường",
        summary: "Khi chi của một danh mục trong tháng này vượt 1,5 lần mức trung bình tháng của 3 tháng liền trước, băng cảnh báo hiện \"<danh mục> cao bất thường: số đã chi, thường khoảng mức trung bình\".",
        howTo: [
          "Chỉ tính khi cả 3 tháng liền trước đều có chi cho danh mục đó; thiếu một tháng thì không báo. Đúng 1,5 lần thì chưa báo.",
          "Chỉ có cho tháng hiện tại. Bấm \"Ẩn\" để tắt đến hết tháng.",
        ],
        story: "6.4",
      },
    ],
  },
  {
    id: "muc-tieu",
    title: "Mục tiêu",
    status: "done",
    intro: "Mục tiêu tiết kiệm do bạn tự ghi số đã dành, và mục tiêu thu nhập theo tháng. Tiền đã dành là ghi chép riêng, không tính vào tổng thu chi của tháng.",
    features: [
      {
        title: "Mục tiêu tiết kiệm",
        summary: "Tạo mục tiêu (tên, số tiền cần đạt, hạn tùy chọn), thêm số tiền đã dành và xem tiến độ ở thẻ \"Tiết kiệm\": đã dành / mục tiêu và phần trăm. Phần trăm là số thật nên có thể trên 100%.",
        howTo: [
          "Nhắn trợ lý, ví dụ \"tạo mục tiêu mua laptop 20 triệu\" hoặc \"thêm 1tr vào mục tiêu laptop\".",
          "Sửa, xóa mục tiêu và khoản đã dành cũng qua trợ lý; xóa mục tiêu là xóa luôn các khoản đã dành, không khôi phục được.",
        ],
        story: "6.3",
      },
      {
        title: "Mục tiêu thu nhập tháng",
        summary: "Đặt mức thu mong muốn và hỏi trợ lý đã đạt bao nhiêu, còn thiếu bao nhiêu.",
        howTo: [
          "Nhắn trợ lý, ví dụ \"đặt mục tiêu thu 20tr\" hoặc \"bỏ mục tiêu thu\".",
          "Mức áp dụng từ tháng nêu trở đi.",
        ],
        story: "6.3",
      },
    ],
  },
  {
    id: "giao-dien",
    title: "Giao diện",
    status: "done",
    features: [
      {
        title: "Sáng, tối và điện thoại",
        summary: "Giao diện tông tím, góc bo tròn, sáng hoặc tối theo cài đặt máy; trên điện thoại thanh bên thành thanh tab dưới và nút thêm khoản nổi.",
        story: "2.4",
      },
    ],
  },
  {
    id: "sach",
    title: "Sách cần đọc",
    status: "done",
    intro: "Danh sách sách muốn đọc, đang đọc và đã đọc, mỗi sách có loại, một ô ghi chú và có thể kèm file PDF để đọc ngay trong app.",
    features: [
      {
        title: "Sách qua chat",
        summary: "Nhắn cho trợ lý để thêm, sửa, xóa, tìm và phân tích sách.",
        howTo: [
          "Bấm nút chat tròn. Nhắn ví dụ \"thêm sách Dune, loại văn\", \"đọc xong Dune\", \"ghi chú thêm cho Dune: chương 2 hay\", \"đang đọc cuốn nào\".",
          "Mọi thay đổi chờ bấm \"Xác nhận\". Loại mới ghi \"(mới)\"; trợ lý chỉ ghi điều bạn nói. \"Ghi chú thêm\" nối thành dòng mới.",
          "Xóa sách có PDF thì thẻ ghi tên file; xác nhận là file bị xóa hẳn, không khôi phục được.",
          "Chat không đọc nội dung PDF, không tải file lên, không đổi trang đang đọc. App không lưu ngày đọc xong.",
          "\"Mua sách 120k\" là khoản chi; muốn vào danh sách sách thì nói thêm.",
        ],
      },
      {
        title: "Thêm sách",
        summary: "Ghi tên sách, tác giả (không bắt buộc) và trạng thái.",
        howTo: [
          "Mở mục \"Sách\", bấm \"Thêm sách\".",
          "Nhập tên; chọn Muốn đọc, Đang đọc hoặc Đã đọc (mặc định là Muốn đọc). Hai sách cùng tên vẫn được lưu.",
        ],
        story: "3.1",
      },
      {
        title: "Import và gắn file PDF",
        summary: "Đưa sách PDF vào thư viện, tối đa 50 MB mỗi file.",
        howTo: [
          "Mở mục \"Sách\", bấm \"Import PDF\" và chọn file: một cuốn mới được tạo ở trạng thái Muốn đọc, tên lấy theo tên file (sửa được).",
          "Sách đã có thì bấm \"Gắn PDF\". \"Thay PDF\" hỏi lại trước, vì file cũ không khôi phục được; trang đang đọc quay về 1.",
          "Xóa sách thì file PDF cũng bị xóa. Bản sao lưu hằng ngày không gồm file PDF.",
          "Cần cấu hình Cloudflare R2 trên máy chủ; chưa có thì app báo chưa cấu hình nơi lưu file.",
        ],
      },
      {
        title: "Đọc sách trong app",
        summary: "Mở PDF ngay trong ThangHub trên máy tính và điện thoại, nhớ trang đang đọc.",
        howTo: [
          "Bấm \"Đọc\" ở dòng sách có PDF; bấm \"‹ Danh sách\" để quay lại.",
          "Lật bằng nút ‹ › hoặc phím mũi tên, hoặc gõ số trang rồi Enter. Dùng − và + để thu phóng, bấm số phần trăm để về vừa bề ngang.",
          "Lần sau mở lại đúng trang đã dừng, kể cả trên thiết bị khác.",
          "Chưa tìm chữ, bôi đậm hay copy chữ trong sách; PDF có mật khẩu chưa mở được.",
        ],
      },
      {
        title: "Đổi trạng thái và ghi chú",
        summary: "Chuyển sách giữa ba trạng thái và giữ một ô ghi chú cho mỗi sách.",
        howTo: [
          "Đổi trạng thái ngay trong danh sách, theo bất kỳ chiều nào.",
          "Bấm \"Ghi chú\" để viết hoặc sửa; xóa trắng thì sách không còn ghi chú.",
        ],
        story: "3.1",
      },
      {
        title: "Phân loại",
        summary: "Gắn cho mỗi sách một loại, ví dụ Piano hoặc Technical, rồi lọc theo loại.",
        howTo: [
          "Khi thêm hoặc sửa sách, gõ vào ô \"Loại\" hoặc chọn từ gợi ý; để trống thì sách chưa phân loại. Gõ khác chữ hoa, chữ thường vẫn tính là cùng một loại.",
          "Chọn ở ô \"Lọc theo loại\", dùng cùng với trạng thái và ô tìm. Loại không còn sách nào thì tự biến mất.",
          "Chưa đổi tên được một loại cho nhiều sách cùng lúc; sửa từng cuốn. Riêng muốn đổi chữ hoa, chữ thường của loại nhiều cuốn đang dùng thì phải xóa loại ở các cuốn khác trước, sửa một cuốn, rồi gắn lại.",
        ],
      },
      {
        title: "Lọc, tìm, sửa và xóa",
        summary: "Lọc theo trạng thái, tìm theo tên, sửa tên và tác giả, xóa sách.",
        howTo: [
          "Chọn Tất cả, Muốn đọc, Đang đọc hoặc Đã đọc; gõ vào ô \"Tìm theo tên\" (không phân biệt hoa thường), kết hợp được cả hai.",
          "Xóa có bước xác nhận và xóa hẳn, không khôi phục được.",
        ],
        story: "3.1",
      },
    ],
  },
  {
    id: "hoc-tieng-anh",
    title: "Học tiếng Anh",
    status: "done",
    intro: "Ghi các lỗi tiếng Anh bạn vừa mắc, AI viết bài ôn cho từng lỗi. Menu có nhóm \"Học tập\" gồm Sách, Học tiếng Anh, Ôn lỗi và Flashcard. Sắp làm: ảnh cho flashcard (nợ kỹ thuật, chưa có ngày làm).",
    features: [
      {
        title: "Ghi lỗi và xem bài ôn",
        summary: "Gõ tự do các lỗi cần ôn, AI tách từng lỗi và viết bài ôn gồm diễn giải, công thức, lưu ý, ví dụ và 10 câu trắc nghiệm.",
        howTo: [
          "Mở \"Học tập\" rồi \"Học tiếng Anh\" (trên điện thoại, bấm tab \"Học tập\" rồi chọn \"Học tiếng Anh\"), gõ các lỗi vào ô \"Các lỗi cần ôn\" (tối đa 3000 ký tự, không cần form) và bấm \"Gửi\".",
          "Ghi chú được lưu ngay và hiện \"Đang xử lý\"; vài chục giây sau các bài ôn hiện bên dưới, bấm tên bài để đọc (đáp án trắc nghiệm chỉ hiện sau khi nộp bài, xem mục làm trắc nghiệm).",
          "AI lỗi hoặc không sinh đủ bài thì ghi chú vẫn còn; bấm \"Thử lại\" để sinh phần còn thiếu, không tạo bài trùng.",
          "Đoạn không có lỗi tiếng Anh nào thì báo không tìm thấy lỗi để ôn.",
          "Chưa có: xóa hay sửa bài.",
        ],
        story: "7.1",
      },
      {
        title: "Task ôn và buổi ôn 22:00 trên Lịch",
        summary: "Mỗi bài ôn thành một task; các bài được gom, tối đa 5 bài một buổi, thành sự kiện 22:00 trên Lịch và nhắc đúng giờ.",
        howTo: [
          "Không cần làm gì: khi bài ôn sẵn sàng, app tự tạo task \"Ôn tiếng Anh: …\" (hạn là ngày buổi ôn) và sự kiện \"Ôn tiếng Anh (N bài)\" lúc 22:00, nhắc ở chuông nhắc việc như mọi sự kiện.",
          "Gửi trước 22:00 thì buổi đầu là tối nay, sau 22:00 thì tối mai. Buổi còn chỗ nhận thêm bài trước; phần còn lại chia đều vào các ngày kế tiếp (12 bài thành 4 + 4 + 4).",
          "Mỗi bài ghi \"buổi ôn 22:00 …\" ở trang Học tiếng Anh. Mô tả task ghi \"Bài ôn: /english?lesson=…\"; dán đường dẫn đó vào trình duyệt để mở bài.",
          "Task hoặc Lịch lỗi thì bài ôn vẫn còn, trang hiện \"Xếp lịch lại\"; bấm để làm phần thiếu, không tạo trùng.",
          "Xóa sự kiện thì task còn; xóa task thì bài ôn còn. Task ôn chưa đạt trắc nghiệm không đổi sang xong bằng tay được (xem mục bên dưới).",
        ],
        story: "7.2",
      },
      {
        title: "Làm trắc nghiệm, đạt 8/10 thì task ôn xong",
        summary: "Mở bài ôn, chọn đáp án cho 10 câu rồi nộp; đạt từ 8/10 thì task ôn tự sang xong.",
        howTo: [
          "Bấm tên bài ở trang Học tiếng Anh, đọc công thức, chọn A–D cho đủ 10 câu rồi bấm \"Nộp bài\" (chưa chọn đủ thì nút bị mờ).",
          "Sau khi nộp thấy điểm, đáp án đúng và giải thích từng câu. Chưa đạt thì bấm \"Làm lại\"; làm bao nhiêu lần cũng được, mỗi lần nộp đều được lưu điểm.",
          "Đạt từ 8/10 lần đầu thì task ôn sang trạng thái xong đứng đầu. Trước đó, đổi task ôn sang xong từ bảng, board, chat hay API đều bị từ chối; các trạng thái khác và task thường đổi bình thường.",
          "Đã đạt thì bạn đổi trạng thái task bằng tay tự do, kể cả mở lại.",
          "Thấy câu hỏi hoặc đáp án sai? Bấm \"Câu hỏi sai? Viết lại bài\" trong hộp bài ôn, xác nhận, rồi đợi vài chục giây: AI viết lại cả bài và 10 câu mới. AI lỗi thì bài cũ được giữ nguyên. Điểm đã nộp, task và buổi ôn không đổi. Bài đã đạt thì không có nút này.",
        ],
        story: "7.3",
      },
      {
        title: "Trang Ôn lỗi",
        summary: "Mọi bài ôn nằm ở một chỗ, bài chưa đạt đứng trước; bấm \"Làm bài\" là làm ngay.",
        howTo: [
          "Mở \"Học tập\" rồi \"Ôn lỗi\". Mục \"Cần ôn\" xếp theo ngày buổi ôn, bài của buổi sớm nhất đứng đầu.",
          "Bấm \"Làm bài\", đọc công thức, làm 10 câu rồi nộp. Đạt từ 8/10 thì task ôn tự sang xong ở module Task và bài chuyển xuống \"Đã đạt\".",
          "Bài đã đạt vẫn mở lại được bằng \"Xem lại\". Ghi lỗi mới vẫn ở trang Học tiếng Anh.",
        ],
      },
      {
        title: "Học flashcard",
        summary: "Trang Flashcard trong nhóm Học tập cho bạn ôn lại các từ đã ghi ở Học tiếng Anh, từng thẻ một.",
        howTo: [
          "Mở menu Học tập, chọn Flashcard (trên điện thoại: thanh Học tập, tab Flashcard). Thẻ hiện từ, cách đọc IPA và nút loa 🔊.",
          "Nghĩ nghĩa của từ rồi bấm \"Lật thẻ\" để xem nghĩa và câu ví dụ; \"Thẻ trước\" và \"Thẻ sau\" để chuyển thẻ, \"Xáo trộn\" để đổi thứ tự (bắt đầu lại từ thẻ đầu).",
          "Thẻ lấy từ phần Từ vựng của Học tiếng Anh; thêm, sửa hay xóa thẻ ở đó. Chưa có từ nào thì trang dẫn bạn sang Học tiếng Anh.",
          "Thẻ xếp theo mức nhớ: từ chưa nhớ đứng trước.",
        ],
        story: "7.5",
      },
      {
        title: "Kiểm tra trí nhớ từ vựng",
        summary: "Gõ lại từ tiếng Anh từ nghĩa của nó; app chấm, nhớ kết quả từng từ và hỏi các từ chưa nhớ trước.",
        howTo: [
          "Ở trang Flashcard chọn \"Kiểm tra\". Mỗi lượt tối đa 10 từ: đọc nghĩa và câu ví dụ đã che từ, gõ từ tiếng Anh rồi Enter. \"Không nhớ\" để xem đáp án, tính là sai.",
          "Chấm không phân biệt hoa thường, khoảng trắng thừa, dấu chấm cuối và chữ \"to\" đầu động từ; sai chính tả là sai.",
          "Từ gõ sai quay lại sau vài từ trong cùng lượt. Lượt sau lấy từ \"Chưa nhớ\" trước, rồi \"Chưa kiểm tra\", \"Đang nhớ\", cuối cùng \"Đã nhớ\".",
          "\"Phân tích\" ghi số từ ở mỗi mức, tỉ lệ gõ đúng và số lần đúng, sai của từng từ. \"Đã nhớ\" là gõ đúng ở 3 ngày khác nhau; gõ đúng nhiều lần trong một ngày chỉ tính một, gõ sai thì tính lại từ đầu.",
          "Sửa chữ của một thẻ thành từ khác thì kết quả của thẻ đó tính lại từ đầu.",
        ],
      },
      {
        title: "Từ vựng và flashcard",
        summary: "Gõ tự do các từ vừa học, AI tạo mỗi từ một thẻ gồm từ, cách đọc IPA, nghĩa tiếng Việt và một câu ví dụ; bấm nút loa để nghe đọc từ; xem, tìm, sửa, xóa thẻ.",
        howTo: [
          "Ở trang Học tiếng Anh, kéo xuống phần \"Từ vựng\", gõ vào ô \"Từ vựng đã học\" (tối đa 3000 ký tự) rồi bấm \"Tạo thẻ\". Thẻ hiện sau vài giây.",
          "AI lỗi thì ghi chú vẫn còn và báo \"Chưa tạo được thẻ\"; bấm \"Thử lại\", không tạo thẻ trùng. Đoạn không có từ vựng thì báo không tìm thấy.",
          "Ô \"Tìm thẻ\" tìm theo từ hoặc nghĩa, không phân biệt hoa thường. \"Sửa\" đổi từ, nghĩa, ví dụ (từ, nghĩa, ví dụ không được trống). \"Xóa\" hỏi lại rồi xóa hẳn.",
          "Cách đọc IPA hiện ngay dưới từ (thẻ cũ chưa có thì để trống; bấm \"Sửa\" để tự điền). Bấm nút loa 🔊 cạnh từ để nghe đọc bằng giọng tiếng Anh của trình duyệt; trình duyệt không hỗ trợ thì không có nút.",
          "Từ vựng không tạo task hay sự kiện Lịch. Thẻ chưa có ảnh; ảnh là việc làm sau.",
        ],
        story: "7.4",
      },
    ],
  },
  {
    id: "khoa-hoc",
    title: "Khóa học tiếng Anh",
    status: "done",
    intro: "Tự tạo khóa học nhiều tầng (môn học → khóa cha → khóa con → bài học → part), mỗi part có video và bài điền chỗ trống, rồi học từng part. Nằm trong nhóm \"Học tập\". Sắp làm: Study Plan, nhiệm vụ hoàn thành khóa, dạng bài khác (trắc nghiệm, chép chính tả), tài liệu đính kèm.",
    features: [
      {
        title: "Học một khóa",
        summary: "Trang Khóa học xếp các khóa cha theo trình độ; mở khóa cha thấy các khóa con, mở khóa con thấy các bài học, mỗi bài có nhiều part, và mỗi part ghi điểm cao nhất.",
        howTo: [
          "Mở \"Học tập\" rồi \"Khóa học\". Chọn chip trình độ hoặc gõ vào \"Tìm khóa học\" để lọc. Khóa chưa có trình độ nằm ở nhóm \"Khác\".",
          "Bấm một khóa cha để xem các khóa con, bấm một khóa con để xem các bài học và part của nó; bấm một part để bắt đầu học. Đường dẫn giữ đúng khóa và part, nên tải lại trang hoặc bấm Back vẫn đúng chỗ.",
        ],
      },
      {
        title: "Màn học: video và bài tập",
        summary: "Bấm một part để vào màn học: video bên trái, đoạn văn có chỗ trống bên phải; gửi bài để biết đúng sai và xem đáp án.",
        howTo: [
          "Xem video (tua được, nút lùi và tới 10 giây); \"Thu gọn\" ẩn video để bài tập rộng hơn.",
          "Điền từng chỗ trống rồi bấm \"Gửi bài\". Không phân biệt hoa thường và khoảng trắng thừa; ô bỏ trống tính sai. Mỗi chỗ trống ghi \"Đúng\" hoặc \"Sai\" kèm đáp án; \"Làm lại\" xóa các ô để làm tiếp. Mọi lần gửi đều được lưu.",
          "Ô \"Các part của bài\" ở dưới để chuyển sang part khác trong cùng bài học; \"Thoát\" về trang khóa con.",
        ],
      },
      {
        title: "Cúp và tiến độ",
        summary: "Mỗi part có tối đa 3 cúp theo điểm cao nhất; khóa cho biết đã xong bao nhiêu part.",
        howTo: [
          "Đúng từ 50% được 1 cúp, từ 80% được 2 cúp, đúng hết được 3 cúp. Làm lại tốt hơn thì lên cúp; làm kém hơn không bị mất cúp.",
          "Sau khi gửi bài, màn học báo số cúp vừa nhận. Mỗi part ghi cúp của nó; thẻ khóa ghi \"x/y bài\" (part có ít nhất 1 cúp trên số part có bài tập, cộng dồn từ các khóa con lên khóa cha) và đầu trang Khóa học ghi tổng số cúp.",
          "Part chỉ có video không có bài tập nên không có cúp và không tính vào \"y\".",
        ],
      },
      {
        title: "Tạo và sửa khóa học",
        summary: "Tạo khóa cha, khóa con, bài học và part; tải video và ảnh bìa, soạn bài điền chỗ trống, đổi thứ tự bài học và part.",
        howTo: [
          "Môn học: ở đầu trang \"Tạo khóa học\" có khối \"Môn học\" để thêm, đổi tên hoặc xóa môn (ví dụ \"Tiếng Anh TOEIC\", \"Toán\"). Mỗi khóa cha thuộc đúng một môn, chọn ở ô \"Môn học\" khi tạo hoặc sửa khóa; khóa con theo môn của khóa cha. Môn còn khóa học thì chưa xóa được, hãy chuyển khóa sang môn khác trước. Các khóa học có từ trước nằm trong môn \"Tiếng Anh TOEIC\". Trang Khóa học có hàng tab môn học khi có từ hai môn, và nhớ môn bạn chọn lần trước.",
          "Mở nhóm \"Cấu hình\" ở menu bên trái, chọn \"Tạo khóa học\" (trang riêng, đường dẫn /config/courses), rồi bấm \"Tạo khóa học\" để tạo khóa cha (tên, trình độ gõ tự do, mô tả). Trang Khóa học chỉ để học; ở đó nút \"Tạo và sửa khóa học\" và \"Sửa khóa học\" đưa bạn sang trang này.",
          "Mở khóa cha, bấm \"Thêm khóa học con\". Khóa con không chứa khóa con khác (chỉ hai tầng) và không có trình độ riêng. Mở khóa con để \"Thêm bài học\"; trong mỗi bài bấm \"Thêm part\". Khóa cha chỉ chứa khóa con, bài học chỉ nằm trong khóa con.",
          "Thêm nhanh nhiều bài: trong khóa con bấm \"Thêm nhanh nhiều bài\", dán danh sách, mỗi dòng một bài (tối đa 100). Các bài được thêm vào cuối khóa theo đúng thứ tự, tất cả hoặc không bài nào. Mặc định bỏ chữ \"Lesson N\" ở đầu dòng vì số bài đã hiện bên cạnh; bỏ chọn ô đó để giữ nguyên tên.",
          "Thêm nhanh nhiều part: trong một bài bấm \"Thêm nhanh nhiều part\", dán danh sách, mỗi dòng một part (tối đa 100). Các part được thêm vào cuối bài theo đúng thứ tự, tất cả hoặc không part nào, chỉ có tên; video, PDF và bài tập thêm sau bằng nút \"Sửa\". Mặc định bỏ chữ \"Part N\" ở đầu dòng vì số part đã hiện bên cạnh.",
          "Part chỉ có PDF, hoặc video + PDF: khi thêm hoặc sửa part, dán link Google Drive của file PDF vào ô \"Link PDF Google Drive\". Part có thể chỉ có PDF, chỉ có video, hoặc cả hai (kèm hoặc không kèm bài tập). Trong màn học PDF hiện ngay dưới video (hoặc một mình nếu part không có video), kèm link \"Mở PDF trên Google Drive\". Danh sách ghi part có gì: Video, PDF, số chỗ trống.",
          "Tài liệu đính kèm: trong mỗi bài học bấm \"Đính kèm tài liệu (PDF)\", nhập tên và dán link Google Drive của file (chia sẻ \"Bất kỳ ai có đường liên kết\"). File vẫn nằm trên Drive, app chỉ giữ link. Trang khóa con hiện tài liệu ngay dưới tên bài, bấm để mở trên Drive ở thẻ mới. Sửa hoặc gỡ ở trang tạo khóa học; gỡ không xóa file trên Drive.",
          "Ảnh bìa (jpg, png, webp, tối đa 5 MB) tải cho khóa cha hoặc khóa con. Nút ↑ ↓ đổi thứ tự bài học và part (khóa con xếp theo ngày tạo). Video của part là link Google Drive: dán vào ô \"Link video Google Drive\" khi thêm hoặc sửa part (không còn nút tải video lên; video đã tải lên trước đây vẫn phát, trừ khi part có link Drive). Video và PDF của Drive hiện trong khung của Drive: file chưa chia sẻ công khai thì khung có nút đăng nhập Google, bạn đăng nhập đúng tài khoản được chia sẻ ngay trong khung. Google Drive chỉ cần \"kết nối\" riêng cho nút AI (xem dưới), kết nối chỉ cho phép đọc file (drive.readonly); Google Calendar kết nối riêng. Có link PDF thì nút \"AI tạo đề từ PDF\" trong form part đọc PDF và điền đề bài cùng bài điền chỗ trống vào form để bạn sửa rồi lưu; mỗi lần bấm là một lần gọi AI, có tính phí, và cần kết nối Google Drive một lần: chưa kết nối thì form hiện nút \"Kết nối Google Drive\" (làm xong Google đưa bạn về trang, phải mở lại form).",
          "Bài tập: viết đoạn văn, đáp án nằm trong [[ ]], nhiều đáp án đúng ngăn bằng |, ví dụ \"I used it to take [[photos|pictures]]\". Form hiện số chỗ trống và báo ngay khi thiếu \"]]\".",
          "Xóa part, bài học hoặc khóa thì mất luôn mọi thứ bên dưới, kể cả video và điểm, không khôi phục được. Video và ảnh lưu trên Cloudflare R2; chưa cấu hình R2 thì không tải lên được nhưng vẫn học được phần chữ.",
        ],
      },
    ],
  },
  {
    id: "lich",
    title: "Lịch và nhắc việc",
    status: "done",
    intro: "Xem sự kiện và task trên lịch theo giờ Việt Nam, và được nhắc sự kiện ngay trong app. Sự kiện có thể lặp hằng ngày, hằng tuần hoặc hằng tháng.",
    features: [
      {
        title: "Việc cần làm hôm nay",
        summary: "Mục \"Hôm nay\" gom các việc đến hạn hôm nay, quá hạn và đang làm dở, kèm số việc còn lại và đã xong.",
        howTo: [
          "Bấm \"Hôm nay\" ở thanh bên. Điện thoại: tab \"Task\" rồi \"Hôm nay\".",
          "Gồm: task hạn hôm nay (cả đã xong), task chưa xong đã quá hạn, và task chưa xong đã đến ngày bắt đầu.",
          "Bấm \"New\" ở đây sẽ tạo task hạn hôm nay. Task quá hạn đã được tự dời sang ngày sau thì không còn ở đây.",
        ],
      },
      {
        title: "Tự dời việc quá hạn",
        summary: "Task chưa Done và bài ôn tiếng Anh chưa đạt mà đã qua ngày thì tự dời sang 2 ngày sau, đúng giờ cũ.",
        howTo: [
          "Việc được tính là quá hạn khi đã hết ngày (giờ Việt Nam); trong ngày vẫn còn hạn đến nửa đêm. Ví dụ hạn 22:00 thứ Hai chưa xong thì sang thứ Ba hạn mới là 22:00 thứ Tư.",
          "Vẫn chưa xong thì dời tiếp, cứ 2 ngày một lần, đến khi task Done. Task đã Done và task không có hạn thì giữ nguyên.",
          "Bài ôn chưa đạt 8/10 chuyển sang buổi 22:00 của ngày mới và sự kiện trên Lịch dời theo (Google Calendar cũng đổi nếu đã kết nối). Bài đã đạt ở lại buổi cũ.",
          "Sự kiện bạn tự tạo trên Lịch không bị dời, vì không có trạng thái xong.",
        ],
      },
      {
        title: "Đẩy sự kiện sang Google Calendar",
        summary: "Kết nối một lần, sau đó sự kiện và task có hạn thêm, sửa, xóa ở đây được đẩy sang lịch chính của Google Calendar.",
        howTo: [
          "Ở trang Lịch bấm \"Kết nối Google Calendar\" rồi cho phép quyền quản lý sự kiện. Không thấy dòng này là máy chủ chưa cấu hình Google.",
          "Sự kiện tự thêm, thêm qua chat và buổi ôn tiếng Anh đều được đẩy sau khoảng 15 giây; sửa, xóa ở đây thì Google đổi theo. Sự kiện một lần đã qua thì không đẩy.",
          "Task có hạn hiện với tiền tố \"Task:\": chỉ có ngày thì là mục cả ngày, có giờ thì đúng giờ. Task Done được thêm dấu ✓; bỏ hạn hoặc xóa task thì mục bên Google mất. Task đã Done hay đã qua từ trước khi kết nối thì không đẩy.",
          "Chỉ đẩy một chiều: sửa bên Google không quay về đây và sẽ bị ghi đè khi sự kiện đó được sửa ở đây. Mỗi sự kiện dài 1 giờ bên Google, kèm nhắc theo mức bạn chọn.",
          "Lỗi mạng thì tự thử lại. Mất quyền thì hiện \"Kết nối lại\". \"Ngắt kết nối\" chỉ ngừng đẩy, không xóa gì bên Google.",
        ],
      },
      {
        title: "Lịch và nhắc việc qua chat",
        summary: "Nhắn cho trợ lý để thêm, sửa, xóa, tìm sự kiện và xử lý nhắc đang hiện.",
        howTo: [
          "Bấm nút chat tròn. Nhắn ví dụ \"thứ 6 9h họp nhóm, nhắc trước 30 phút\", \"dời họp mai sang 10h\", \"tuần sau có gì\", \"hoãn nhắc uống thuốc\".",
          "Mọi thay đổi, kể cả đánh dấu đã xem và hoãn 10 phút, chờ bấm \"Xác nhận\". Sự kiện lặp chỉ sửa, xóa được cả chuỗi.",
          "Nhắc mới luôn là một sự kiện lịch. Mức nhắc: đúng giờ, trước 10, 30, 60 phút hoặc 1 ngày. Thiếu giờ thì trợ lý hỏi lại.",
          "Câu có chữ \"nhắc\" và giờ thì vào lịch; việc phải làm không xin nhắc (\"mai nộp báo cáo\") thành task.",
        ],
      },
      {
        title: "Lịch tháng",
        summary: "Lịch kiểu MUI Scheduler, tuần bắt đầu thứ Hai, gồm cả sự kiện và task.",
        howTo: [
          "Mở mục \"Lịch\". Bấm ‹ hoặc › để đổi tháng, \"Hôm nay\" để về hôm nay; nút khung bên mở lịch nhỏ để nhảy nhanh tới một ngày.",
          "Sự kiện màu chàm. Task màu cam có dấu ☐, task ở trạng thái đánh dấu \"Xong\" màu xám và là ☑. Task nằm ở Due date, không có thì ở Start date; không có ngày nào thì không hiện.",
          "Ngày nhiều việc ghi \"+N việc nữa\" (trên điện thoại ghi \"+N\"); bấm để xem đủ.",
          "Bấm một task để sang trang Task và mở nó; nút quay lại của trình duyệt đưa về đúng kiểu xem và ngày đang xem.",
          "Chưa nhắc hạn task.",
        ],
        story: "5.5",
      },
      {
        title: "Xem theo tuần, ngày và danh sách",
        summary: "Lưới chia theo giờ cho một tuần hoặc một ngày, hoặc danh sách 12 ngày tới, cùng sự kiện và task như lưới tháng.",
        howTo: [
          "Chọn Ngày, Tuần, Tháng hoặc Danh sách ở nút kiểu xem (trên điện thoại nằm trong \"Mở menu\"); app nhớ kiểu dùng gần nhất trên máy đó.",
          "Bấm sự kiện để xem, sửa, xóa; bấm task để sang trang Task. Trên màn hình cảm ứng, chạm vào việc rồi bấm nút bút chì để mở.",
          "Việc có giờ là một ô dài 1 giờ, việc không giờ ở hàng \"Cả ngày\". Lưới mở từ 07:00.",
          "Bấm chỗ trống của một giờ rồi chọn \"Thêm sự kiện\" hoặc \"Thêm task\" để tạo đúng ngày giờ đó; ở hàng \"Cả ngày\" thì không điền giờ.",
          "Chưa có giờ kết thúc nên chưa kéo giãn được thời lượng.",
        ],
        story: "5.7",
      },
      {
        title: "Kéo thả để dời việc",
        summary: "Kéo sự kiện hoặc task sang giờ hay ngày khác là lưu luôn.",
        howTo: [
          "Ở Tuần hoặc Ngày, kéo tới giờ mới (bước 15 phút). Ở Tháng, kéo sang ngày khác và giữ nguyên giờ.",
          "Task kéo lên hàng \"Cả ngày\" thì bỏ giờ; sự kiện luôn phải có giờ nên giữ giờ cũ.",
          "Sự kiện lặp không kéo được: bấm vào để sửa cả chuỗi. Task đã xong cũng không kéo được.",
          "Lưu không được thì việc trở về chỗ cũ và có thông báo.",
        ],
      },
      {
        title: "Việc hôm nay",
        summary: "Đầu trang Lịch ghi số sự kiện hôm nay, số task đến hạn hôm nay và số task quá hạn.",
        howTo: [
          "Bấm vào số task để xem danh sách và mở từng task.",
          "Chỉ đếm task chưa xong và tính theo Due date; task chỉ có Start date không tính.",
        ],
        story: "5.5",
      },
      {
        title: "Thêm sự kiện",
        summary: "Ghi tên, ngày, giờ, mức nhắc và ghi chú.",
        howTo: [
          "Mở mục \"Lịch\", bấm \"Thêm sự kiện\"; hoặc bấm vào một ngày trên lưới rồi chọn \"Thêm sự kiện\" để điền sẵn ngày.",
          "Từ một ngày cũng bấm được \"Thêm task\": chỉ cần tên (để trống được), task có Due date là ngày đó.",
          "Chọn nhắc đúng giờ, trước 10 phút, 30 phút, 1 giờ hoặc 1 ngày. Với sự kiện một lần, giờ nhắc đã qua thì vẫn lưu nhưng không nhắc; sự kiện lặp thì nhắc từ lần kế.",
        ],
        story: "4.1",
      },
      {
        title: "Sự kiện lặp",
        summary: "Đặt một lần cho lịch lặp hằng ngày, hằng tuần hoặc hằng tháng; mỗi lần được nhắc riêng.",
        howTo: [
          "Khi thêm sự kiện, chọn kiểu ở ô \"Lặp\"; ngày đã chọn là ngày bắt đầu.",
          "Hằng tháng vào ngày 29, 30 hoặc 31 thì tháng ngắn hơn lấy ngày cuối tháng.",
          "Chưa chọn được thứ trong tuần hay ngày kết thúc lặp.",
        ],
        story: "4.2",
      },
      {
        title: "Sửa và xóa sự kiện",
        summary: "Bấm một sự kiện trên lịch để xem, sửa hoặc xóa, kể cả sự kiện đã qua; với sự kiện lặp, thay đổi áp cho cả chuỗi.",
        howTo: [
          "Bấm sự kiện, rồi \"Sửa\", đổi và \"Lưu thay đổi\". Bấm \"Xóa\" rồi \"Xác nhận xóa\" để bỏ.",
          "Xóa, hoặc đổi ngày, giờ, mức nhắc, kiểu lặp, thì nhắc chưa đến và nhắc đang hoãn của sự kiện bị bỏ. Chỉ đổi tên hay ghi chú thì giữ.",
          "Nhắc đang hiện trên chuông vẫn còn tới khi bạn bấm \"Đã xem\".",
        ],
        story: "4.2",
      },
      {
        title: "Chuông nhắc việc",
        summary: "Đến giờ, nút \"Nhắc việc\" ở đầu trang có chấm và số nhắc chưa xem, thường trong vòng một phút.",
        howTo: [
          "Bấm \"Nhắc việc\" để mở danh sách.",
          "\"Đã xem\" để bỏ nhắc; \"Hoãn 10 phút\" để được nhắc lại.",
          "Chỉ nhắc khi đang mở app; chưa gửi email hay thông báo của trình duyệt.",
          "Số liệu nhắc đúng giờ đo lúc máy chủ cho nhắc hiện, không đo lúc bạn nhìn thấy.",
        ],
        story: "4.1",
      },
    ],
  },
  {
    id: "task",
    title: "Task",
    status: "done",
    intro: "Một bảng việc cần làm với các cột như database của Notion. Trên điện thoại là danh sách thẻ.",
    features: [
      {
        title: "Task qua chat",
        summary: "Nhắn cho trợ lý để thêm, sửa, xóa, tìm và phân tích task.",
        howTo: [
          "Bấm nút chat tròn. Nhắn ví dụ \"mai nộp báo cáo, ưu tiên cao\", \"báo cáo xong rồi\", \"dời hạn sang thứ 6\", \"task nào quá hạn\", \"xóa task báo cáo\".",
          "Mọi thay đổi chờ bấm \"Xác nhận\"; sửa nhiều task trong một tin xác nhận một lần, tối đa 30.",
          "Tag và loại task chưa có được tạo khi xác nhận, thẻ ghi \"(mới)\". Trạng thái, ưu tiên, effort và giá trị cột riêng chỉ chọn cái đang có. Cột và giá trị vẫn quản lý ở mục Task.",
          "Task không làm chuông reo: muốn được nhắc thì nói \"nhắc\" kèm giờ để tạo sự kiện lịch.",
          "App không lưu ngày hoàn thành, nên hỏi \"tuần này xong mấy việc\" được đếm theo hạn.",
        ],
      },
      {
        title: "Lọc task theo tag",
        summary: "Thanh tag phía trên bảng chỉ giữ lại task có tag bạn chọn; chọn tag mặc định để mỗi lần vào trang Task đã lọc sẵn.",
        howTo: [
          "Bấm một hoặc nhiều tag: task có ít nhất một trong các tag đó được giữ lại. Bấm \"Tất cả\" để bỏ lọc.",
          "Lựa chọn chỉ dùng cho lần xem này. Bấm \"Đặt làm mặc định\" (hiện khi lựa chọn khác mặc định) để lần sau vào trang Task tự lọc theo các tag đó; mặc định dùng chung cho mọi thiết bị.",
          "Chọn \"Tất cả\" rồi đặt làm mặc định để quay về xem mọi task. Xóa một tag thì tag đó cũng rời khỏi mặc định.",
          "Task vừa bấm \"New\" khi đang lọc vẫn hiện dù chưa có tag, để bạn nhập tiếp.",
        ],
      },
      {
        title: "Bộ lọc nâng cao, sắp xếp và phân trang",
        summary: "Lọc task theo mọi cột của bảng, sắp xếp bằng cách bấm tiêu đề cột, và xem 20 task mỗi trang. Mặc định task quá hạn và chưa xong đứng đầu.",
        howTo: [
          "Bấm \"Bộ lọc nâng cao\" (kèm số tiêu chí đang dùng). Mỗi ô chọn thu hẹp danh sách ngay, đầu hộp ghi \"Có N / M task\"; bấm \"Xong\" để đóng, \"Xóa bộ lọc\" để bỏ hết.",
          "Có: Chưa thực hiện, Quá hạn, Task name và Description chứa chữ, Status, Tags, Priority, Task type, Effort level (chọn nhiều giá trị, có \"Chưa đặt\" cho ô trống), Start date và Due date theo khoảng ngày, và cả các cột bạn tự thêm (chữ, số, ngày, chọn, checkbox). Các tiêu chí kết hợp với nhau (và).",
          "Thứ tự mặc định: quá hạn chưa xong, rồi chưa xong (hạn gần nhất trước), rồi đã xong. Task vừa tạo nằm trên cùng.",
          "Bấm mũi tên cạnh tên cột để sắp xếp tăng dần, bấm lần nữa giảm dần, lần thứ ba về thứ tự mặc định. Ô trống luôn ở cuối.",
          "Bảng và danh sách trên điện thoại hiện 20 task một trang; dưới bảng chọn 10, 20, 50 hoặc 100 dòng và bấm ‹ › để đổi trang.",
        ],
      },
      {
        title: "Ghi và sửa task",
        summary: "Bảng gồm Task name, Status, Tags, Start date, Due date, Priority, Task type, Description và Effort level.",
        howTo: [
          "Mở mục \"Task\", bấm \"New\": dòng mới nằm cuối bảng với Status Not started; tên có thể để trống.",
          "Bấm vào một ô để sửa. Ô chữ: Enter hoặc bấm ra ngoài thì lưu, Esc thì bỏ; trong Description, Shift+Enter xuống dòng.",
          "Ở Tags và Task type, gõ tên chưa có rồi chọn \"Tạo\" để thêm giá trị mới; gõ khác chữ hoa thường vẫn là một giá trị.",
          "Start date và Due date có thể có giờ hoặc không, theo giờ Việt Nam.",
          "Trên điện thoại, bấm vào thẻ để sửa các cột đang hiện rồi bấm \"Lưu\".",
        ],
        story: "5.1",
      },
      {
        title: "Sửa giá trị của cột",
        summary: "Thêm, đổi tên, đổi màu, sắp thứ tự và xóa giá trị của Status, Tags, Priority, Task type và Effort level.",
        howTo: [
          "Bấm tiêu đề cột trong bảng, hoặc bấm \"Cột\" rồi chọn cột. Mỗi thay đổi được lưu ngay.",
          "Sửa tên rồi Enter hoặc rời ô; chọn màu; bấm mũi tên để đổi thứ tự. Tên đã có trong cột thì không dùng lại được.",
          "Trạng thái đứng đầu danh sách (ghi \"Mặc định\") là trạng thái của task mới.",
          "Đánh dấu \"Xong\" cho những trạng thái tính là đã xong; có thể nhiều hoặc không cái nào.",
          "Xóa giá trị đang có task dùng thì phải chọn giá trị thay thế; cột được để trống thì chọn \"Để trống\" cũng được. Status luôn còn ít nhất một. Không hoàn tác được.",
        ],
        story: "5.2",
      },
      {
        title: "Cột riêng",
        summary: "Thêm cột của bạn theo bảy kiểu: chữ, số, chọn một, chọn nhiều, ngày giờ, checkbox, link.",
        howTo: [
          "Bấm \"Cột\", nhập tên (tối đa 50 ký tự, không trùng cột khác), chọn kiểu rồi \"Thêm cột\". Cột mới đứng cuối.",
          "Nhập ngay trong ô; điện thoại nhập trong hộp sửa task (thẻ không ghi thêm cột riêng). Ô số nhận số âm và số lẻ viết bằng dấu phẩy hay chấm, không tách hàng nghìn. Link phải bắt đầu bằng http:// hoặc https:// và mở ở tab mới.",
          "Cột chọn riêng: gõ tên mới ngay trong ô để tạo giá trị; sửa và xóa giá trị như Priority, Tags.",
          "Bấm tiêu đề cột để đổi tên hoặc \"Xóa cột\". Xóa cột bỏ luôn mọi giá trị trong cột đó, app ghi số task bị ảnh hưởng và không khôi phục được.",
          "Chưa sắp lại thứ tự cột, chưa đổi kiểu cột; ngày trong cột riêng không lên Lịch.",
        ],
        story: "5.6",
      },
      {
        title: "Ẩn và hiện cột",
        summary: "Mọi cột trừ Task name ẩn được; lựa chọn giống nhau trên mọi máy.",
        howTo: [
          "Bấm tiêu đề cột rồi \"Ẩn cột\", hoặc bấm \"Cột\" và bỏ dấu \"Hiện\".",
          "Cột đã ẩn không còn ở bảng, thẻ trên điện thoại và hộp sửa task; giá trị vẫn còn. Đánh dấu \"Hiện\" lại thì cột về đúng chỗ cũ.",
        ],
        story: "5.6",
      },
      {
        title: "Xóa task",
        summary: "Xóa có bước xác nhận và không khôi phục được.",
        howTo: [
          "Bấm \"Xóa\" ở cuối dòng (hoặc \"Xóa task\" trong hộp sửa trên điện thoại) rồi xác nhận.",
          "Chưa lọc, board, nhắc hạn.",
        ],
        story: "5.1",
      },
    ],
  },
  {
    id: "du-an",
    title: "Dự án",
    status: "done",
    intro: "Mỗi dự án có Task, Chiến lược, Mục tiêu và Tài khoản riêng, liên kết với nhau.",
    features: [
      {
        title: "Cấu hình dự án",
        summary: "Thêm, sửa, xóa dự án. Mỗi dự án hiện thành một mục con dưới nhóm \"Dự án\" ở thanh bên.",
        howTo: [
          "Cấu hình › Dự án › \"Thêm dự án\". Tên tối đa 100 ký tự, không trùng.",
          "Điện thoại: tab \"Tài khoản\" rồi \"Dự án\".",
          "Xóa dự án sẽ xóa luôn chiến lược, mục tiêu và tài khoản của nó; task vẫn còn, chỉ không thuộc dự án nào.",
        ],
      },
      {
        title: "Task của dự án",
        summary: "Dùng chung bảng Task: cùng cột, trạng thái, bộ lọc. Task của dự án vẫn hiện ở trang Task và Lịch.",
        howTo: [
          "Trong dự án, bấm \"New\" để tạo task thuộc dự án đó.",
          "Trang Task có thêm cột Dự án, Mục tiêu, Tài khoản để gắn, lọc và sắp xếp.",
          "Đổi dự án của một task sẽ bỏ mục tiêu và tài khoản cũ.",
        ],
      },
      {
        title: "Chiến lược và mục tiêu",
        summary: "Liên kết theo tầng Chiến lược → Mục tiêu → Task; tiến độ tự tính từ task đã xong.",
        howTo: [
          "Tab Chiến lược: \"Thêm mục tiêu\" trên một chiến lược để tạo mục tiêu nằm dưới nó.",
          "Tab Mục tiêu: \"Thêm task\" để tạo task phục vụ mục tiêu; bấm tên task để mở.",
        ],
      },
      {
        title: "Ghi tài khoản của dự án",
        summary: "Ghi lại link, tên đăng nhập, mật khẩu và ghi chú; mật khẩu che trên màn hình, bấm mới hiện hoặc sao chép.",
        howTo: [
          "Mật khẩu được lưu nguyên văn trong cơ sở dữ liệu (chưa mã hóa), nên cũng có trong bản sao lưu cơ sở dữ liệu.",
          "Gắn tài khoản cho task bằng cột Tài khoản; chat trợ lý không đọc được bảng tài khoản.",
        ],
      },
    ],
  },
  {
    id: "page-facebook",
    title: "Page Facebook",
    status: "done",
    intro: "Ghi lại các page Facebook đang quản lý và việc cần làm cho từng page. App không kết nối hay đọc dữ liệu từ Facebook.",
    features: [
      {
        title: "Danh sách page",
        summary: "Thêm, sửa, xóa page: tên, link và ghi chú.",
        howTo: [
          "Mục \"Page Facebook\" ở thanh bên, bấm \"Thêm page\". Tên tối đa 100 ký tự, không trùng.",
          "Điện thoại: tab \"Tài khoản\" rồi \"Page Facebook\".",
          "Xóa page không xóa task; task chỉ không còn thuộc page nào.",
        ],
      },
      {
        title: "Task của page",
        summary: "Bấm vào page để xem việc cần làm; dùng chung bảng Task nên cùng cột, trạng thái và bộ lọc.",
        howTo: [
          "Trong page, bấm \"New\" để tạo task thuộc page đó.",
          "Task của page vẫn hiện ở trang Task và Lịch; trang Task có cột Page để gắn, lọc và sắp xếp.",
        ],
      },
    ],
  },
];

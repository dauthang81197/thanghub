package com.thanghub.expense;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Writes a new workbook from the app's data: values only, no formulas. The transaction sheet and the labels of the
 * planning sheets are those {@link WorkbookReader} and {@link PlanWorkbookReader} read, so the file can be brought
 * back in. Text is always written as text, so a note starting with "=" stays a note.
 */
final class ExportWorkbook {
    static final String TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    record Entry(LocalDate date, String kind, String category, BigDecimal amount, String note) {}

    record Content(LocalDate today, List<Entry> entries, ReportService.Report report, Map<UUID, String> categories,
            PlanService.View plan) {}

    /** A fraction shown as a percent. */
    private record Percent(BigDecimal outOfHundred) {}

    private final XSSFWorkbook book = new XSSFWorkbook();
    private final CellStyle date = format("dd/mm/yyyy");
    private final CellStyle money = format("#,##0;-#,##0");
    private final CellStyle cents = format("#,##0.00;-#,##0.00");
    private final CellStyle percent = format("0.##%");
    private final CellStyle heading = heading();

    private ExportWorkbook() {}

    static byte[] write(Content content) {
        ExportWorkbook export = new ExportWorkbook();
        try (XSSFWorkbook book = export.book; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            export.transactions(content.entries());
            export.months(content.report());
            export.categories(content.report(), content.categories());
            if (content.plan() != null) {
                export.plan(content);
                export.fund(content.plan());
                export.forecast(content.plan());
            }
            book.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void transactions(List<Entry> entries) {
        Writer sheet = sheet(WorkbookReader.SHEET, 14, 16, 20, 16, 50);
        sheet.header("Ngày", "Loại", "Danh mục", "Số tiền", "Ghi chú");
        for (Entry e : entries) {
            boolean savings = WorkbookReader.fold(e.category()).equals(WorkbookReader.SAVINGS);
            String kind = switch (e.kind()) {
                case "income" -> "Thu";
                case "expense" -> savings ? WorkbookReader.PLAIN_EXPENSE : "Chi";
                case "saving" -> savings ? "Chi" : WorkbookReader.DEPOSIT;
                case "withdraw" -> savings ? "Chi" : WorkbookReader.WITHDRAWAL;
                default -> throw new IllegalStateException("Unknown kind " + e.kind());
            };
            // In the savings category the sheet writes money taken back out as a negative amount.
            BigDecimal amount = savings && e.kind().equals("withdraw") ? e.amount().negate() : e.amount();
            sheet.row(e.date(), kind, e.category(), amount, e.note());
        }
    }

    private void months(ReportService.Report report) {
        Writer sheet = sheet("Tổng hợp", 12, 16, 16, 16, 16, 16, 14, 10, 18);
        sheet.header("Tháng", "Thu", "Chi", "Gửi tiết kiệm", "Rút tiết kiệm", "Tiết kiệm ròng", "Tiết kiệm / thu",
                "Số ngày", "Chi TB / ngày");
        report.months().forEach(m -> month(sheet, label(m.month()), m));
        month(sheet, "Tổng", report.total());
    }

    private void month(Writer sheet, String label, ReportService.Row m) {
        sheet.row(label, m.income(), m.expense(), m.saved(), m.withdrawn(), m.netSaving(),
                m.savingRate() == null ? "–" : new Percent(m.savingRate()), m.days(), m.dailyExpense());
    }

    private void categories(ReportService.Report report, Map<UUID, String> names) {
        Writer sheet = sheet("Chi theo danh mục", 22, 16, 16, 16, 16, 16, 16);
        Object[] header = new Object[report.months().size() + 4];
        header[0] = "Danh mục";
        for (int i = 0; i < report.months().size(); i++) {
            header[i + 1] = label(report.months().get(i).month());
        }
        header[header.length - 3] = "Tổng";
        header[header.length - 2] = "Tỷ trọng";
        header[header.length - 1] = "Trung bình tháng";
        sheet.header(header);
        for (ReportService.CategoryRow c : report.categories()) {
            Object[] row = new Object[header.length];
            row[0] = names.getOrDefault(c.categoryId(), "");
            for (int i = 0; i < c.byMonth().size(); i++) {
                row[i + 1] = c.byMonth().get(i);
            }
            row[row.length - 3] = c.total();
            row[row.length - 2] = c.share() == null ? "–" : new Percent(c.share());
            row[row.length - 1] = c.monthlyAverage();
            sheet.row(row);
        }
    }

    private void plan(Content content) {
        PlanService.View view = content.plan();
        Plan.Assumptions a = view.assumptions();
        PlanMath.Spendable spendable = view.overview().spendable();
        PlanMath.Today today = view.overview().today();
        Writer sheet = sheet(PlanWorkbookReader.PLAN, 46, 18, 14, 10);
        sheet.header("KẾ HOẠCH TIẾT KIỆM");
        sheet.row("Ngày nhận lương kế tiếp",
                PlanMath.paydayOnOrBefore(content.today(), a.payday()).plusMonths(1));
        sheet.row("Lương dự kiến", a.salary());
        sheet.row("Tiền nhà", a.rent());
        sheet.row("Mục tiêu tiết kiệm", new Percent(a.savingPercent()));
        sheet.row("Mức chi tiêu thực tế theo thói quen / ngày", a.dailySpend());
        sheet.row("Ngày ghi nhận", a.balanceDate());
        sheet.row("Tổng tiền trong tài khoản", a.totalMoney());
        sheet.row("Trong đó: tiền tiết kiệm", a.savingsBalance());
        sheet.blank();
        sheet.header("CÒN TIÊU ĐẾN NGÀY LƯƠNG " + DAY.format(spendable.nextPayday()));
        sheet.row("Phải trả trước ngày lương", spendable.owed());
        sheet.row("Còn tiêu được", spendable.amount());
        sheet.row("Mỗi ngày", spendable.perDay());
        sheet.blank();
        sheet.header("KỲ LƯƠNG TỪ " + DAY.format(today.from()) + " (tính ngày " + DAY.format(content.today()) + ")");
        sheet.row("Trần mỗi ngày", today.cap());
        sheet.row("Đã chi trong kỳ", today.spent());
        sheet.row("Dự phóng cả kỳ", today.projected());
        sheet.row("Tối đa cả kỳ", today.max());
        sheet.blank();
        sheet.header("KHOẢN PHẢI TRẢ", "Số tiền", "Hạn", "Đã trả");
        view.dues().forEach(d -> sheet.row(d.name(), d.amount(), d.dueOn(), d.paid() ? "Rồi" : "Chưa"));
        sheet.blank();
        sheet.header("KHÔNG TÍNH VÀO CHI SINH HOẠT");
        view.excluded().forEach(id -> sheet.row(content.categories().getOrDefault(id, "")));
    }

    private void fund(PlanService.View view) {
        Plan.Assumptions a = view.assumptions();
        PlanMath.Emergency e = view.overview().emergency();
        Writer sheet = sheet(PlanWorkbookReader.FUND, 34, 18, 16, 16, 18, 18);
        sheet.header("QUỸ DỰ PHÒNG");
        sheet.row("Tiền nhà / tháng", a.emergencyRent());
        sheet.row("Sinh hoạt tối thiểu / tháng", a.emergencyLiving());
        sheet.row("Số tháng cần dự phòng", a.emergencyMonths());
        sheet.row("Chi thiết yếu / tháng khi siết", a.emergencyTight());
        sheet.row("Thưởng tháng 13", a.emergencyBonus());
        sheet.row("Chi Tết dự kiến", a.emergencyTetSpend());
        sheet.blank();
        sheet.row("Tiết kiệm hiện có", e.savings());
        sheet.row("Mục tiêu quỹ", e.target());
        sheet.row("Còn thiếu", e.gap());
        sheet.blank();
        sheet.header("Mốc", "Gửi thêm", "Thưởng", "Chi Tết", "Có thưởng", "Không thưởng");
        e.milestones().forEach(m -> sheet.row(m.date(), m.transfer(), m.bonus(), m.tetSpend(), m.withBonus(),
                m.without()));
        if (a.notes() != null) {
            sheet.blank();
            // The reader takes everything under this heading, so it comes last. One cell keeps blank lines and indents.
            sheet.header("QUY TẮC");
            sheet.row(a.notes());
        }
    }

    private void forecast(PlanService.View view) {
        Plan.Assumptions a = view.assumptions();
        PlanMath.Forecast f = view.overview().forecast();
        Writer sheet = sheet(PlanWorkbookReader.FORECAST, 34, 16, 10, 16, 16, 16, 16, 16, 16, 16, 16);
        sheet.header("DỰ BÁO ĐẾN TẾT (mùng 1 = " + DAY.format(a.tetDate()) + ")");
        sheet.row("Kỳ lương đầu: dự báo từ ngày", a.forecastFrom());
        sheet.row("Thưởng Tháng 13 (Tết)", a.tetBonus());
        sheet.row("Ngân sách dự kiến chi cho Tết", a.tetBudget());
        sheet.blank();
        sheet.header("Từ ngày", "Đến trước ngày", "Số ngày", "Lương", "Tiền nhà", "Tiết kiệm", "Dự kiến chi",
                "Còn dư", "Chi thực tế", "Dư thực tế", "Chênh lệch");
        f.periods().forEach(p -> period(sheet, p.from(), p));
        period(sheet, "Tổng", f.total());
        sheet.blank();
        sheet.row("Còn dư sau Tết", f.tet().left());
        sheet.row("Tổng gom được đến hết Tết", f.tet().gathered());
    }

    private static void period(Writer sheet, Object first, PlanMath.Period p) {
        sheet.row(first, p.to(), p.days(), p.income(), p.rent(), p.saving(), p.expected(), p.left(), p.actual(),
                p.actualLeft(), p.difference());
    }

    private static String label(YearMonth month) {
        return month.getMonthValue() + "/" + month.getYear();
    }

    private CellStyle format(String pattern) {
        CellStyle style = book.createCellStyle();
        style.setDataFormat(book.createDataFormat().getFormat(pattern));
        return style;
    }

    private CellStyle heading() {
        Font bold = book.createFont();
        bold.setBold(true);
        CellStyle style = book.createCellStyle();
        style.setFont(bold);
        return style;
    }

    /** Widths are in characters; measuring the text would need fonts the server does not have. */
    private Writer sheet(String name, int... widths) {
        XSSFSheet sheet = book.createSheet(name);
        for (int i = 0; i < widths.length; i++) {
            sheet.setColumnWidth(i, widths[i] * 256);
        }
        return new Writer(sheet);
    }

    private final class Writer {
        private final XSSFSheet sheet;
        private int next;

        private Writer(XSSFSheet sheet) {
            this.sheet = sheet;
        }

        void blank() {
            next++;
        }

        void header(Object... values) {
            XSSFRow row = write(values);
            row.forEach(cell -> cell.setCellStyle(heading));
        }

        void row(Object... values) {
            write(values);
        }

        private XSSFRow write(Object[] values) {
            XSSFRow row = sheet.createRow(next++);
            for (int i = 0; i < values.length; i++) {
                if (values[i] != null) {
                    set(row.createCell(i), values[i]);
                }
            }
            return row;
        }

        private void set(XSSFCell cell, Object value) {
            switch (value) {
                // Excel has no date before 1900; written as text, a mistyped year is at least not lost.
                case LocalDate day when day.getYear() < 1900 -> cell.setCellValue(day.toString());
                case LocalDate day -> {
                    cell.setCellValue(day);
                    cell.setCellStyle(date);
                }
                case BigDecimal amount -> {
                    cell.setCellValue(amount.doubleValue());
                    cell.setCellStyle(amount.stripTrailingZeros().scale() > 0 ? cents : money);
                }
                case Percent p -> {
                    cell.setCellValue(p.outOfHundred().movePointLeft(2).doubleValue());
                    cell.setCellStyle(percent);
                }
                case Integer number -> cell.setCellValue(number);
                default -> cell.setCellValue(value.toString());
            }
        }
    }
}

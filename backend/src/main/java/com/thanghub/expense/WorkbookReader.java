package com.thanghub.expense;

import com.thanghub.core.web.ApiProblem;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.web.ErrorResponseException;

/** Reads the transaction sheet of the owner's workbook. Nothing is calculated: formula cells give their saved value. */
final class WorkbookReader {
    static final String SHEET = "Giao dịch";
    static final int MAX_ROWS = 5000;
    static final String SAVINGS = "tiết kiệm";
    /** Kinds only the app's own export writes, for what the original sheet's two kinds cannot say. */
    static final String DEPOSIT = "Gửi tiết kiệm";
    static final String WITHDRAWAL = "Rút tiết kiệm";
    static final String PLAIN_EXPENSE = "Khoản chi";
    private static final List<String> COLUMNS = List.of("Ngày", "Loại", "Danh mục", "Số tiền", "Ghi chú");

    /** One entry as the sheet has it, already translated to the app's kinds. */
    record Item(int row, LocalDate date, String kind, String category, BigDecimal amount, String note) {}

    /** A row that cannot be taken; {@code row} is the number Excel shows. */
    record Problem(int row, String reason) {}

    record Content(List<Item> items, List<Problem> problems) {}

    private static final class BadRow extends RuntimeException {
        BadRow(String reason) {
            super(reason, null, false, false);
        }
    }

    private WorkbookReader() {}

    static Content read(InputStream in) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(in)) {
            Sheet sheet = sheet(workbook);
            Map<String, Integer> columns = columns(sheet.getRow(sheet.getFirstRowNum()));
            List<Item> items = new ArrayList<>();
            List<Problem> problems = new ArrayList<>();
            for (Row row : sheet) {
                if (row.getRowNum() == sheet.getFirstRowNum()) {
                    continue;
                }
                Cell date = row.getCell(columns.get("Ngày"));
                String kind = text(row.getCell(columns.get("Loại")));
                // Blank rows and the totals typed under the table have neither a date nor a kind.
                if (kind.isEmpty() && !isDate(date)) {
                    continue;
                }
                if (items.size() + problems.size() >= MAX_ROWS) {
                    throw bad("Sheet \"" + SHEET + "\" có quá " + MAX_ROWS + " dòng");
                }
                try {
                    items.add(item(row, columns, date, kind));
                } catch (BadRow e) {
                    problems.add(new Problem(row.getRowNum() + 1, e.getMessage()));
                }
            }
            return new Content(items, problems);
        } catch (ErrorResponseException e) {
            throw e;
        } catch (IOException | RuntimeException e) { // POI reports a broken or foreign file in many types
            throw bad("Không đọc được file. Chỉ nhận file Excel .xlsx");
        }
    }

    private static Item item(Row row, Map<String, Integer> columns, Cell dateCell, String kindText) {
        if (!isDate(dateCell)) {
            throw new BadRow("Ngày bị thiếu hoặc không phải ô kiểu ngày");
        }
        LocalDate date = dateCell.getLocalDateTimeCellValue().toLocalDate();
        String written = fold(kindText);
        String kind = switch (written) {
            case "thu" -> "income";
            case "chi", "khoản chi" -> "expense";
            case "gửi tiết kiệm" -> "saving";
            case "rút tiết kiệm" -> "withdraw";
            case "" -> throw new BadRow("Thiếu loại");
            default -> throw new BadRow("Loại phải là \"Thu\" hoặc \"Chi\"");
        };
        String category = text(row.getCell(columns.get("Danh mục")));
        if (category.isEmpty()) {
            throw new BadRow("Thiếu danh mục");
        }
        if (category.length() > 100) {
            throw new BadRow("Tên danh mục dài quá 100 ký tự");
        }
        BigDecimal amount = amount(row.getCell(columns.get("Số tiền")));
        // The sheet writes savings as spending in one category, and money taken back out as a negative amount.
        if (written.equals("chi") && fold(category).equals(SAVINGS) && amount.signum() != 0) {
            kind = amount.signum() > 0 ? "saving" : "withdraw";
            amount = amount.abs();
        }
        if (amount.signum() <= 0) {
            throw new BadRow("Số tiền phải lớn hơn 0");
        }
        String note = text(row.getCell(columns.get("Ghi chú")));
        if (note.length() > ExpenseService.MAX_NOTE) {
            throw new BadRow("Ghi chú dài quá " + ExpenseService.MAX_NOTE + " ký tự");
        }
        return new Item(row.getRowNum() + 1, date, kind, category, amount, note.isEmpty() ? null : note);
    }

    private static BigDecimal amount(Cell cell) {
        if (cell == null || type(cell) != CellType.NUMERIC) {
            throw new BadRow("Số tiền bị thiếu hoặc không phải ô kiểu số");
        }
        BigDecimal amount = BigDecimal.valueOf(cell.getNumericCellValue());
        BigDecimal stripped = amount.stripTrailingZeros();
        if (stripped.scale() > 2) {
            throw new BadRow("Số tiền tối đa 2 chữ số thập phân");
        }
        if (stripped.precision() - stripped.scale() > 12) {
            throw new BadRow("Số tiền quá lớn");
        }
        return amount.setScale(2);
    }

    private static Sheet sheet(XSSFWorkbook workbook) {
        for (Sheet sheet : workbook) {
            if (fold(sheet.getSheetName()).equals(fold(SHEET))) {
                return sheet;
            }
        }
        throw bad("File không có sheet \"" + SHEET + "\"");
    }

    private static Map<String, Integer> columns(Row header) {
        Map<String, Integer> found = new HashMap<>();
        if (header != null) {
            for (Cell cell : header) {
                String title = fold(text(cell));
                COLUMNS.stream().filter(c -> fold(c).equals(title))
                        .forEach(c -> found.putIfAbsent(c, cell.getColumnIndex()));
            }
        }
        List<String> missing = COLUMNS.stream().filter(c -> !found.containsKey(c)).toList();
        if (!missing.isEmpty()) {
            throw bad("Sheet \"" + SHEET + "\" thiếu cột: " + String.join(", ", missing));
        }
        return found;
    }

    private static CellType type(Cell cell) {
        return cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
    }

    private static boolean isDate(Cell cell) {
        return cell != null && type(cell) == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell);
    }

    private static String text(Cell cell) {
        if (cell == null) {
            return "";
        }
        return switch (type(cell)) {
            case STRING -> clean(cell.getStringCellValue());
            case NUMERIC -> BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
            default -> "";
        };
    }

    /** Vietnamese letters typed on different machines can be composed differently; store one form. */
    static String clean(String s) {
        return s == null ? "" : Normalizer.normalize(s, Normalizer.Form.NFC).strip();
    }

    static String fold(String s) {
        return clean(s).toLowerCase(Locale.ROOT);
    }

    private static ErrorResponseException bad(String detail) {
        return ApiProblem.badRequest("file", detail);
    }
}

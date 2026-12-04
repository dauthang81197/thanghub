package com.thanghub.expense;

import com.thanghub.core.web.ApiProblem;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.web.ErrorResponseException;

/**
 * Finds the assumptions of the owner's planning sheets by the label in column A, with the value beside it in column B.
 * What is not found is named, for the owner to type.
 */
final class PlanWorkbookReader {
    private static final String PLAN = "Kế hoạch tiết kiệm";
    private static final String FUND = "Quỹ dự phòng";
    private static final String FORECAST = "Dự báo đến Tết";
    private static final Pattern TET = Pattern.compile("mùng 1 = (\\d{1,2})/(\\d{1,2})/(\\d{4})");

    /** {@code values} are keyed by the field names of the plan; {@code missing} says which labels were not read. */
    record Found(Map<String, String> values, List<String> missing) {}

    private final XSSFWorkbook workbook;
    private final Map<String, String> values = new LinkedHashMap<>();
    private final List<String> missing = new ArrayList<>();

    private PlanWorkbookReader(XSSFWorkbook workbook) {
        this.workbook = workbook;
    }

    static Found read(InputStream in) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(in)) {
            return new PlanWorkbookReader(workbook).read();
        } catch (ErrorResponseException e) {
            throw e;
        } catch (IOException | RuntimeException e) { // POI reports a broken or foreign file in many types
            throw ApiProblem.badRequest("file", "Không đọc được file. Chỉ nhận file Excel .xlsx");
        }
    }

    private Found read() {
        if (sheet(PLAN) == null && sheet(FUND) == null && sheet(FORECAST) == null) {
            throw ApiProblem.badRequest("file",
                    "File không có sheet \"" + PLAN + "\", \"" + FUND + "\" hay \"" + FORECAST + "\"");
        }
        take(PLAN, "Lương dự kiến", "salary", PlanWorkbookReader::number);
        take(PLAN, "Tiền nhà", "rent", PlanWorkbookReader::number);
        take(PLAN, "Mục tiêu tiết kiệm", "savingPercent", PlanWorkbookReader::percent);
        take(PLAN, "Mức chi tiêu thực tế theo thói quen", "dailySpend", PlanWorkbookReader::number);
        take(PLAN, "Ngày nhận lương kế tiếp", "payday", PlanWorkbookReader::dayOfMonth);
        take(PLAN, "Ngày ghi nhận", "balanceDate", PlanWorkbookReader::date);
        take(PLAN, "Tổng tiền trong tài khoản", "totalMoney", PlanWorkbookReader::number);
        take(PLAN, "Trong đó: tiền tiết kiệm", "savingsBalance", PlanWorkbookReader::number);
        take(FUND, "Tiền nhà / tháng", "emergencyRent", PlanWorkbookReader::number);
        take(FUND, "Sinh hoạt tối thiểu", "emergencyLiving", PlanWorkbookReader::number);
        take(FUND, "Số tháng cần dự phòng", "emergencyMonths", PlanWorkbookReader::number);
        take(FUND, "Chi thiết yếu / tháng khi siết", "emergencyTight", PlanWorkbookReader::number);
        take(FUND, "Thưởng tháng 13", "emergencyBonus", PlanWorkbookReader::number);
        take(FUND, "Chi Tết dự kiến", "emergencyTetSpend", PlanWorkbookReader::number);
        take(FORECAST, "Kỳ lương", "forecastFrom", PlanWorkbookReader::date);
        take(FORECAST, "Thưởng Tháng 13", "tetBonus", PlanWorkbookReader::number);
        take(FORECAST, "Ngân sách dự kiến chi cho Tết", "tetBudget", PlanWorkbookReader::number);
        tetDate();
        rules();
        return new Found(values, missing);
    }

    private void take(String sheetName, String label, String field, Function<Cell, String> as) {
        Row row = find(sheet(sheetName), label);
        String value = row == null ? null : as.apply(row.getCell(1));
        if (value == null) {
            missing.add(sheetName + ": " + label);
        } else {
            values.put(field, value);
        }
    }

    private void tetDate() {
        Sheet sheet = sheet(FORECAST);
        if (sheet != null && sheet.getRow(0) != null) {
            Matcher m = TET.matcher(text(sheet.getRow(0).getCell(0)));
            if (m.find()) {
                try {
                    values.put("tetDate", LocalDate.of(Integer.parseInt(m.group(3)), Integer.parseInt(m.group(2)),
                            Integer.parseInt(m.group(1))).toString());
                    return;
                } catch (DateTimeException e) {
                    // said below
                }
            }
        }
        missing.add(FORECAST + ": ngày mùng 1 Tết ở tiêu đề");
    }

    /** The lines under the heading of the rules, kept as the owner's notes. */
    private void rules() {
        Sheet sheet = sheet(FUND);
        Row heading = find(sheet, "Quy tắc");
        if (heading == null) {
            return;
        }
        List<String> lines = new ArrayList<>();
        for (Row row : sheet) {
            String line = row.getRowNum() > heading.getRowNum() ? text(row.getCell(0)) : "";
            if (!line.isEmpty()) {
                lines.add(line);
            }
        }
        if (!lines.isEmpty()) {
            String notes = String.join("\n", lines);
            values.put("notes", notes.substring(0, Math.min(notes.length(), PlanService.MAX_NOTES)));
        }
    }

    private Sheet sheet(String name) {
        for (Sheet sheet : workbook) {
            if (WorkbookReader.fold(sheet.getSheetName()).equals(WorkbookReader.fold(name))) {
                return sheet;
            }
        }
        return null;
    }

    /** The first row whose column A starts with the label. */
    private static Row find(Sheet sheet, String label) {
        if (sheet != null) {
            for (Row row : sheet) {
                if (WorkbookReader.fold(text(row.getCell(0))).startsWith(WorkbookReader.fold(label))) {
                    return row;
                }
            }
        }
        return null;
    }

    private static CellType type(Cell cell) {
        return cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
    }

    private static String text(Cell cell) {
        return cell != null && type(cell) == CellType.STRING ? WorkbookReader.clean(cell.getStringCellValue()) : "";
    }

    private static BigDecimal numeric(Cell cell) {
        return cell == null || type(cell) != CellType.NUMERIC ? null : BigDecimal.valueOf(cell.getNumericCellValue());
    }

    private static String number(Cell cell) {
        BigDecimal value = numeric(cell);
        return value == null ? null
                : value.setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    /** A cell formatted as a percent holds a fraction. */
    private static String percent(Cell cell) {
        BigDecimal value = numeric(cell);
        if (value == null) {
            return null;
        }
        if (value.compareTo(BigDecimal.ONE) <= 0) {
            value = value.movePointRight(2);
        }
        return value.setScale(2, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private static LocalDate day(Cell cell) {
        return numeric(cell) != null && DateUtil.isCellDateFormatted(cell)
                ? cell.getLocalDateTimeCellValue().toLocalDate() : null;
    }

    private static String date(Cell cell) {
        LocalDate day = day(cell);
        return day == null ? null : day.toString();
    }

    private static String dayOfMonth(Cell cell) {
        LocalDate day = day(cell);
        return day == null || day.getDayOfMonth() > 28 ? null : String.valueOf(day.getDayOfMonth());
    }
}

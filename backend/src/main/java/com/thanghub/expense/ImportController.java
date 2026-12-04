package com.thanghub.expense;

import static com.thanghub.expense.ExpenseController.money;

import com.thanghub.core.web.ApiProblem;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.function.Function;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

/** The uploaded workbook is read from the request and never kept. */
@RestController
@RequestMapping("/api/v1/expense/import")
class ImportController {
    static final long MAX_BYTES = 2 * 1024 * 1024;
    private static final String TOO_LARGE = "File tối đa 2 MB";

    record MonthView(String month, int rows, int added, String income, String expense, String saved, String withdrawn,
            String netSaving) {}

    record OutcomeView(int added, int duplicates, List<String> newCategories, List<WorkbookReader.Problem> problems,
            List<MonthView> months) {}

    private final ImportService service;

    ImportController(ImportService service) {
        this.service = service;
    }

    /** What an import of this file would do. Writes nothing. */
    @PostMapping("/preview")
    OutcomeView preview(@RequestParam("file") MultipartFile file) {
        return with(file, service::preview);
    }

    @PostMapping
    OutcomeView run(@RequestParam("file") MultipartFile file) {
        return with(file, service::run);
    }

    /** The servlet container refuses a huge upload before any method runs; say so about the right field. */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ProblemDetail tooLarge() {
        return ApiProblem.tooLarge("file", TOO_LARGE).getBody();
    }

    private static OutcomeView with(MultipartFile file, Function<InputStream, ImportService.Outcome> action) {
        if (file.getSize() > MAX_BYTES) {
            throw ApiProblem.tooLarge("file", TOO_LARGE);
        }
        try (InputStream in = file.getInputStream()) {
            return view(action.apply(in));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static OutcomeView view(ImportService.Outcome o) {
        return new OutcomeView(o.added(), o.duplicates(), o.newCategories(), o.problems(), o.months().stream()
                .map(m -> new MonthView(m.month().toString(), m.rows(), m.added(), money(m.income()),
                        money(m.expense()), money(m.saved()), money(m.withdrawn()),
                        money(m.saved().subtract(m.withdrawn()))))
                .toList());
    }
}

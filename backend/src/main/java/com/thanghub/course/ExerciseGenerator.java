package com.thanghub.course;

import com.thanghub.core.assistant.TextGenerator;
import com.thanghub.core.web.ApiProblem;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Writes a fill-in-the-blanks exercise from a PDF on Drive. It runs only when the owner asks, once per click, and
 * returns text for the owner to read and fix before saving: nothing is stored here.
 */
@Service
class ExerciseGenerator {
    private static final Logger LOG = LoggerFactory.getLogger(ExerciseGenerator.class);

    /** The model reads at most 32 MB of PDF; a smaller limit keeps a call quick and cheap. */
    static final long MAX_PDF = 20L * 1024 * 1024;

    record Draft(String exerciseTitle, String exerciseText) {}

    private static final String SYSTEM = """
            You turn the exercises in a language-learning PDF into one fill-in-the-blanks exercise.
            Write every blank as [[answer]]; when several answers are correct write [[answer|other answer]].
            Keep the text of the PDF as it is, in its own language, and blank out only the words the exercise asks for.
            If the PDF has no exercise, make one from its main text, blanking about one word in ten of key vocabulary.
            Answer in exactly this shape and nothing else: the first line is TITLE: followed by the instruction for
            the learner in one line, then the exercise text from the second line on. No markdown, no commentary.""";

    private final DriveAccess drive;
    private final TextGenerator ai;

    ExerciseGenerator(DriveAccess drive, TextGenerator ai) {
        this.drive = drive;
        this.ai = ai;
    }

    Draft generate(String pdfUrl) {
        String id = CourseService.pdfId(pdfUrl);
        if (id == null) {
            throw ApiProblem.badRequest("pdfUrl", "Hãy nhập link PDF Google Drive trước");
        }
        if (!drive.connected()) {
            throw ApiProblem.conflict("drive", "Hãy kết nối Google Drive trước để đọc file PDF");
        }
        byte[] pdf;
        try {
            pdf = drive.fetch(id, MAX_PDF);
        } catch (IOException | RuntimeException e) {
            LOG.warn("PDF not read from Drive: {}", e.getClass().getSimpleName());
            throw ApiProblem.conflict("pdfUrl", "Không đọc được file PDF trên Google Drive, kiểm tra quyền xem file");
        }
        if (pdf == null) {
            throw ApiProblem.tooLarge("pdfUrl", "PDF lớn quá, tối đa 20 MB");
        }
        String answer;
        try {
            answer = ai.generate(SYSTEM, pdf, "Write the exercise from this PDF.");
        } catch (TextGenerator.Unavailable e) {
            throw ApiProblem.of(HttpStatus.SERVICE_UNAVAILABLE, "AI chưa dùng được lúc này, hãy thử lại sau");
        }
        return parse(answer);
    }

    /** The first line is the title, the rest the exercise; an answer that does not parse is refused, not saved. */
    static Draft parse(String answer) {
        String s = answer == null ? "" : answer.strip();
        String title = "";
        if (s.regionMatches(true, 0, "TITLE:", 0, 6)) {
            int end = s.indexOf('\n');
            title = (end < 0 ? s.substring(6) : s.substring(6, end)).strip();
            s = end < 0 ? "" : s.substring(end + 1).strip();
        }
        try {
            if (!s.isEmpty() && GapFill.parse(s).blanks() > 0) {
                return new Draft(title, s);
            }
        } catch (org.springframework.web.ErrorResponseException e) {
            // blanks written wrongly: the same answer as no exercise at all
        }
        throw ApiProblem.of(HttpStatus.BAD_GATEWAY, "AI chưa tạo được đề từ file này, hãy thử lại");
    }
}

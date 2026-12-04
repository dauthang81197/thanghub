package com.thanghub.expense;

import com.thanghub.core.category.Category;
import com.thanghub.core.category.CategoryService;
import com.thanghub.core.web.ApiProblem;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.ErrorResponseException;

/** The chat that records entries: the model proposes, {@link ExpenseService} checks and records. */
@Service
class AssistantService {
    static final int PAGE = 50;
    static final int MAX_TEXT = 2000;
    static final int MAX_IMAGE_BYTES = 4 * 1024 * 1024;
    private static final int MAX_ENTRIES = 30;
    private static final String BAD_ANSWER = "Trợ lý AI đọc ra dữ liệu không hợp lệ nên chưa ghi gì. Hãy gửi lại, nói rõ hơn.";

    record Incoming(String id, String text, String imageType, String imageData) {}

    /** An entry as it is now; {@code entry} is null once it has been deleted. */
    record Recorded(UUID id, ExpenseEntry entry) {}

    record Exchange(ChatMessageRepository.Row row, List<Recorded> entries) {}

    record Page(List<Exchange> exchanges, boolean hasMore) {}

    private final AssistantModel model;
    private final ExpenseService expenses;
    private final ExpenseEntryRepository entries;
    private final CategoryService categories;
    private final ChatMessageRepository messages;
    private final TransactionTemplate transaction;
    private final Clock clock;

    AssistantService(AssistantModel model, ExpenseService expenses, ExpenseEntryRepository entries,
            CategoryService categories, ChatMessageRepository messages, PlatformTransactionManager transactions,
            Clock clock) {
        this.model = model;
        this.expenses = expenses;
        this.entries = entries;
        this.categories = categories;
        this.messages = messages;
        this.transaction = new TransactionTemplate(transactions);
        this.clock = clock;
    }

    /** Sending the same id again answers with what was already recorded. No transaction is open while the model reads. */
    Exchange send(Incoming incoming) {
        UUID id = parseId(incoming.id(), "id");
        Optional<ChatMessageRepository.Row> earlier = messages.row(id);
        if (earlier.isPresent()) {
            return exchange(earlier.get());
        }
        String text = incoming.text() == null || incoming.text().isBlank() ? null : incoming.text().trim();
        if (text != null && text.length() > MAX_TEXT) {
            throw ApiProblem.badRequest("text", "Tin nhắn tối đa " + MAX_TEXT + " ký tự");
        }
        AssistantModel.Picture picture = picture(incoming);
        if (text == null && picture == null) {
            throw ApiProblem.badRequest("text", "Hãy nhập tin nhắn hoặc chọn ảnh");
        }
        if (!model.configured()) {
            throw problem(HttpStatus.SERVICE_UNAVAILABLE, "Chưa cấu hình trợ lý AI (thiếu ANTHROPIC_API_KEY).");
        }
        List<String> names = categories.list().stream().filter(c -> !c.isArchived()).map(Category::getName).toList();
        AssistantModel.Answer answer;
        try {
            answer = model.read(new AssistantModel.Request(text, picture, expenses.today(), names));
        } catch (AssistantModel.Unavailable e) {
            throw problem(HttpStatus.BAD_GATEWAY, e.getMessage());
        }
        if (answer.entries().size() > MAX_ENTRIES
                || answer.entries().stream().anyMatch(p -> p == null || !wholeDong(p.amount()))) {
            throw problem(HttpStatus.BAD_GATEWAY, BAD_ANSWER);
        }
        try {
            transaction.executeWithoutResult(status -> record(id, text, picture, answer));
        } catch (ErrorResponseException e) { // everything was rolled back
            // Either a proposal failed the checks, or the same id arrived twice and the other one took a new
            // category name first.
            return messages.row(id).map(this::exchange)
                    .orElseThrow(() -> problem(HttpStatus.BAD_GATEWAY, BAD_ANSWER));
        } catch (org.springframework.dao.DataIntegrityViolationException e) { // the same id arrived twice at once
            return messages.row(id).map(this::exchange).orElseThrow(() -> e);
        }
        return exchange(messages.row(id).orElseThrow());
    }

    private void record(UUID id, String text, AssistantModel.Picture picture, AssistantModel.Answer answer) {
        Map<String, Category> known = categories.list().stream()
                .collect(Collectors.toMap(c -> key(c.getName()), Function.identity(), (a, b) -> a));
        List<String> archived = answer.entries().stream()
                .map(p -> known.get(key(p.category())))
                .filter(c -> c != null && c.isArchived())
                .map(Category::getName)
                .distinct()
                .toList();
        List<UUID> recorded = new ArrayList<>();
        String reply = answer.reply() == null ? "" : answer.reply().trim();
        if (!archived.isEmpty()) {
            reply = "Chưa ghi gì: danh mục \"" + String.join("\", \"", archived)
                    + "\" đang lưu trữ. Hãy bỏ lưu trữ, hoặc gửi lại và nói danh mục khác.";
        } else if (answer.entries().isEmpty()) {
            if (reply.isEmpty()) {
                reply = "Mình chưa thấy khoản nào để ghi.";
            }
        } else {
            Map<String, String> created = new LinkedHashMap<>();
            for (AssistantModel.Proposal p : answer.entries()) {
                Category category = known.get(key(p.category()));
                if (category == null) {
                    category = categories.create(p.category());
                    known.put(key(category.getName()), category);
                    created.put(category.getName(), category.getName());
                }
                recorded.add(expenses.create(new ExpenseService.Draft(
                        p.kind(), p.amount(), p.date(), category.getId().toString(), p.note())).getId());
            }
            String done = "Đã ghi " + recorded.size() + " khoản.";
            if (!created.isEmpty()) {
                done += " Đã tạo danh mục mới: " + String.join(", ", created.values()) + ".";
            }
            reply = reply.isEmpty() ? done : done + " " + reply;
        }
        if (reply.length() > MAX_TEXT) {
            reply = reply.substring(0, MAX_TEXT);
        }
        messages.saveAndFlush(new ChatMessage(id, text, picture == null ? null : picture.bytes(),
                picture == null ? null : picture.mediaType(), reply, recorded, Instant.now(clock)));
    }

    /** Oldest first; {@code before} is the id of the oldest exchange already shown. */
    Page history(String before) {
        Limit limit = Limit.of(PAGE + 1);
        List<ChatMessageRepository.Row> rows;
        if (before == null || before.isBlank()) {
            rows = messages.latest(limit);
        } else {
            ChatMessageRepository.Row from = messages.row(parseId(before, "before"))
                    .orElseThrow(() -> ApiProblem.notFound("Tin nhắn không tồn tại"));
            rows = messages.before(from.getCreatedAt(), from.getId(), limit);
        }
        List<ChatMessageRepository.Row> page = new ArrayList<>(rows.subList(0, Math.min(PAGE, rows.size())));
        Collections.reverse(page);
        return new Page(page.stream().map(this::exchange).toList(), rows.size() > PAGE);
    }

    ChatMessage withImage(UUID id) {
        return messages.findById(id)
                .filter(m -> m.getImage() != null)
                .orElseThrow(() -> ApiProblem.notFound("Ảnh không tồn tại"));
    }

    private Exchange exchange(ChatMessageRepository.Row row) {
        List<UUID> ids = Arrays.stream(row.getEntryIds().split(",")).filter(s -> !s.isEmpty()).map(UUID::fromString).toList();
        Map<UUID, ExpenseEntry> now = entries.findAllById(ids).stream()
                .collect(Collectors.toMap(ExpenseEntry::getId, Function.identity()));
        return new Exchange(row, ids.stream().map(i -> new Recorded(i, now.get(i))).toList());
    }

    private static AssistantModel.Picture picture(Incoming incoming) {
        if (incoming.imageData() == null || incoming.imageData().isEmpty()) {
            return null;
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(incoming.imageData());
        } catch (IllegalArgumentException e) {
            throw ApiProblem.badRequest("image", "Ảnh bị hỏng, hãy chọn lại");
        }
        if (bytes.length > MAX_IMAGE_BYTES) {
            throw ApiProblem.badRequest("image", "Ảnh tối đa 4 MB");
        }
        String actual = typeOf(bytes);
        if (actual == null || !actual.equals(incoming.imageType())) {
            throw ApiProblem.badRequest("image", "Chỉ nhận ảnh JPEG, PNG hoặc WebP");
        }
        return new AssistantModel.Picture(actual, bytes);
    }

    /** What the first bytes say the file is, whatever the sender claims. */
    private static String typeOf(byte[] b) {
        if (startsWith(b, 0, 0xFF, 0xD8, 0xFF)) {
            return "image/jpeg";
        }
        if (startsWith(b, 0, 0x89, 'P', 'N', 'G')) {
            return "image/png";
        }
        if (startsWith(b, 0, 'R', 'I', 'F', 'F') && startsWith(b, 8, 'W', 'E', 'B', 'P')) {
            return "image/webp";
        }
        return null;
    }

    private static boolean startsWith(byte[] bytes, int from, int... expected) {
        if (bytes.length < from + expected.length) {
            return false;
        }
        for (int i = 0; i < expected.length; i++) {
            if ((bytes[from + i] & 0xFF) != expected[i]) {
                return false;
            }
        }
        return true;
    }

    /** Digits only: "45.000" would otherwise be read as 45. */
    private static boolean wholeDong(String amount) {
        return amount != null && amount.matches("[0-9]+");
    }

    private static String key(String categoryName) {
        return categoryName == null ? "" : categoryName.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private static UUID parseId(String raw, String field) {
        try {
            return UUID.fromString(raw == null ? "" : raw);
        } catch (IllegalArgumentException e) {
            throw ApiProblem.badRequest(field, "Mã tin nhắn không hợp lệ");
        }
    }

    private static ErrorResponseException problem(HttpStatus status, String detail) {
        return ApiProblem.of(status, detail);
    }
}

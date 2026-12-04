package com.thanghub.expense;

import com.thanghub.core.category.Category;
import com.thanghub.core.category.CategoryService;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/expense/assistant/messages")
class AssistantController {
    record RecordedView(UUID id, ExpenseController.EntryView entry) {}

    record MessageView(UUID id, String text, boolean hasImage, String reply, List<RecordedView> entries,
            Instant createdAt) {}

    record HistoryView(List<MessageView> messages, boolean hasMore) {}

    private final AssistantService service;
    private final CategoryService categories;

    AssistantController(AssistantService service, CategoryService categories) {
        this.service = service;
        this.categories = categories;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    MessageView send(@RequestBody AssistantService.Incoming body) {
        AssistantService.Exchange exchange = service.send(body);
        return view(exchange, categoryNames());
    }

    @GetMapping
    HistoryView history(@RequestParam(required = false) String before) {
        AssistantService.Page page = service.history(before);
        Map<UUID, String> names = categoryNames();
        return new HistoryView(page.exchanges().stream().map(e -> view(e, names)).toList(), page.hasMore());
    }

    @GetMapping("/{id}/image")
    ResponseEntity<byte[]> image(@PathVariable UUID id) {
        ChatMessage message = service.withImage(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(message.getImageType()))
                .cacheControl(CacheControl.noStore())
                .body(message.getImage());
    }

    private Map<UUID, String> categoryNames() {
        return categories.list().stream().collect(Collectors.toMap(Category::getId, Category::getName, (a, b) -> a));
    }

    private static MessageView view(AssistantService.Exchange exchange, Map<UUID, String> names) {
        ChatMessageRepository.Row row = exchange.row();
        List<RecordedView> recorded = exchange.entries().stream()
                .map(r -> new RecordedView(r.id(), r.entry() == null ? null
                        : ExpenseController.view(r.entry(), names.getOrDefault(r.entry().getCategoryId(), ""))))
                .toList();
        return new MessageView(row.getId(), row.getText(), row.getImageType() != null, row.getReply(), recorded,
                row.getCreatedAt());
    }
}

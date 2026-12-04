package com.thanghub.core.assistant;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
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
@RequestMapping("/api/v1/assistant/messages")
class ChatController {
    record ChangeView(String title, List<Preview.Line> lines) {}

    record MessageView(UUID id, String text, boolean hasImage, String reply, List<ChangeView> changes, String status,
            String statusNote, Instant createdAt) {}

    record HistoryView(List<MessageView> messages, boolean hasMore) {}

    private final ChatService service;

    ChatController(ChatService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    MessageView send(@RequestBody ChatService.Incoming body) {
        return view(service.send(body));
    }

    @PostMapping("/{id}/confirm")
    MessageView confirm(@PathVariable UUID id) {
        return view(service.confirm(id));
    }

    @PostMapping("/{id}/cancel")
    MessageView cancel(@PathVariable UUID id) {
        return view(service.cancel(id));
    }

    @GetMapping
    HistoryView history(@RequestParam(required = false) String before) {
        ChatService.Page page = service.history(before);
        return new HistoryView(page.exchanges().stream().map(ChatController::view).toList(), page.hasMore());
    }

    @GetMapping("/{id}/image")
    ResponseEntity<byte[]> image(@PathVariable UUID id) {
        ChatMessage message = service.withImage(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(message.getImageType()))
                .cacheControl(CacheControl.noStore())
                .body(message.getImage());
    }

    private static MessageView view(ChatService.Exchange exchange) {
        ChatMessageRepository.Row row = exchange.row();
        return new MessageView(row.getId(), row.getText(), row.getImageType() != null, row.getReply(),
                exchange.actions().stream()
                        .map(a -> new ChangeView(a.preview().title(), a.preview().lines()))
                        .toList(),
                row.getStatus(), row.getStatusNote(), row.getCreatedAt());
    }
}

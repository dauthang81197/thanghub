package com.thanghub.expense;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Persistable;

/**
 * One exchange with the assistant. The id comes from the browser, so the row is always inserted, never merged:
 * the same message sent twice at once fails on the primary key and records nothing the second time.
 */
@Entity
@Table(name = "expense_chat_message")
class ChatMessage implements Persistable<UUID> {
    @Id
    private UUID id;

    @Column(length = 2000)
    private String text;

    private byte[] image;

    @Column(name = "image_type", length = 20)
    private String imageType;

    @Column(nullable = false, length = 2000)
    private String reply;

    @Column(name = "entry_ids", nullable = false, columnDefinition = "text")
    private String entryIds;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Transient
    private boolean stored;

    protected ChatMessage() {}

    ChatMessage(UUID id, String text, byte[] image, String imageType, String reply, List<UUID> entryIds,
            Instant createdAt) {
        this.id = id;
        this.text = text;
        this.image = image;
        this.imageType = imageType;
        this.reply = reply;
        this.entryIds = entryIds.stream().map(UUID::toString).collect(Collectors.joining(","));
        this.createdAt = createdAt;
    }

    @Override
    public UUID getId() { return id; }

    @Override
    public boolean isNew() { return !stored; }

    @PostLoad
    @PostPersist
    void markStored() { stored = true; }

    byte[] getImage() { return image; }
    String getImageType() { return imageType; }
}

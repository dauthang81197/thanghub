package com.thanghub.core.assistant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/**
 * One exchange, with the changes it proposed. The id comes from the browser, so the row is always inserted, never
 * merged: the same message sent twice at once fails on the primary key.
 */
@Entity
@Table(name = "core_chat_message")
class ChatMessage implements Persistable<UUID> {
    static final String NONE = "none";
    static final String PENDING = "pending";

    @Id
    private UUID id;

    @Column(length = 2000)
    private String text;

    private byte[] image;

    @Column(name = "image_type", length = 20)
    private String imageType;

    @Column(nullable = false, columnDefinition = "text")
    private String reply;

    @Column(nullable = false, columnDefinition = "text")
    private String actions;

    @Column(nullable = false, length = 10)
    private String status;

    @Column(name = "status_note", length = 500)
    private String statusNote;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Transient
    private boolean stored;

    protected ChatMessage() {}

    ChatMessage(UUID id, String text, byte[] image, String imageType, String reply, String actions, String status,
            Instant createdAt) {
        this.id = id;
        this.text = text;
        this.image = image;
        this.imageType = imageType;
        this.reply = reply;
        this.actions = actions;
        this.status = status;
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

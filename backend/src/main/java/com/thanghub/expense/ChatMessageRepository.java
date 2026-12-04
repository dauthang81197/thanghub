package com.thanghub.expense;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface ChatMessageRepository extends JpaRepository<ChatMessage, UUID> {
    /** An exchange without its picture, so listing the history never loads the bytes. */
    interface Row {
        UUID getId();
        String getText();
        String getImageType();
        String getReply();
        String getEntryIds();
        Instant getCreatedAt();
    }

    String ROW = "select m.id as id, m.text as text, m.imageType as imageType, m.reply as reply, "
            + "m.entryIds as entryIds, m.createdAt as createdAt from ChatMessage m ";

    @Query(ROW + "where m.id = :id")
    Optional<Row> row(UUID id);

    @Query(ROW + "order by m.createdAt desc, m.id desc")
    List<Row> latest(Limit limit);

    @Query(ROW + "where m.createdAt < :at or (m.createdAt = :at and m.id < :id) order by m.createdAt desc, m.id desc")
    List<Row> before(Instant at, UUID id, Limit limit);
}

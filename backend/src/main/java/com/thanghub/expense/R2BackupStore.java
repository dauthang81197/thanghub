package com.thanghub.expense;

import com.thanghub.core.storage.R2Bucket;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Backups in the same private R2 bucket the books use, under their own prefix. */
@Component
class R2BackupStore implements BackupStore {
    private final R2Bucket bucket;

    R2BackupStore(@Value("${app.r2.endpoint:}") String endpoint,
            @Value("${app.r2.access-key-id:}") String accessKeyId,
            @Value("${app.r2.secret-access-key:}") String secretAccessKey,
            @Value("${app.r2.bucket:}") String bucket) {
        this.bucket = new R2Bucket(endpoint, accessKeyId, secretAccessKey, bucket);
    }

    @Override
    public boolean configured() {
        return bucket.configured();
    }

    @Override
    public void put(String key, byte[] content) {
        bucket.put(key, ExportWorkbook.TYPE, () -> new ByteArrayInputStream(content), content.length);
    }

    @Override
    public byte[] get(String key) {
        try (InputStream in = bucket.open(key)) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void delete(String key) {
        bucket.delete(key);
    }
}

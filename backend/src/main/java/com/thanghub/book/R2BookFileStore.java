package com.thanghub.book;

import com.thanghub.core.storage.R2Bucket;
import java.io.InputStream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Book PDFs in the private R2 bucket. */
@Component
class R2BookFileStore implements BookFileStore {
    private static final String TYPE = "application/pdf";

    private final R2Bucket bucket;

    R2BookFileStore(@Value("${app.r2.endpoint:}") String endpoint,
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
    public void put(String key, Source source, long size) {
        bucket.put(key, TYPE, source::open, size);
    }

    @Override
    public InputStream open(String key) {
        return bucket.open(key);
    }

    @Override
    public void delete(String key) {
        bucket.delete(key);
    }
}

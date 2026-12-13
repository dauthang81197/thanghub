package com.thanghub.course;

import com.thanghub.core.storage.R2Bucket;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Course videos and covers in the private R2 bucket, read through signed links. */
@Component
class R2CourseFileStore implements CourseFileStore {
    private final R2Bucket bucket;

    R2CourseFileStore(@Value("${app.r2.endpoint:}") String endpoint,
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
    public void put(String key, String contentType, Source source, long size) {
        bucket.put(key, contentType, source::open, size);
    }

    @Override
    public String link(String key, Duration ttl) {
        return bucket.presignGet(key, ttl);
    }

    @Override
    public void delete(String key) {
        bucket.delete(key);
    }
}

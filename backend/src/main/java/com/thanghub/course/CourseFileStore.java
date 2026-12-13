package com.thanghub.course;

import java.time.Duration;

/** Where the videos and cover images are kept. Failures surface as runtime exceptions. */
interface CourseFileStore {
    /** A stream that can be opened again, so an upload can be retried. */
    interface Source {
        java.io.InputStream open() throws java.io.IOException;
    }

    boolean configured();

    void put(String key, String contentType, Source source, long size);

    /** A link the browser reads the file from, valid for {@code ttl}. */
    String link(String key, Duration ttl);

    void delete(String key);
}

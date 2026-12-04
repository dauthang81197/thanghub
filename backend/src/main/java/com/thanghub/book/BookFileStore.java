package com.thanghub.book;

import java.io.InputStream;

/** Where the PDF files are kept. Failures surface as runtime exceptions. */
interface BookFileStore {
    /** A stream that can be opened again, so an upload can be retried. */
    interface Source {
        InputStream open() throws java.io.IOException;
    }

    boolean configured();

    void put(String key, Source source, long size);

    /** The caller closes the stream. */
    InputStream open(String key);

    void delete(String key);
}

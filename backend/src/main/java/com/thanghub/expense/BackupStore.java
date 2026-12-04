package com.thanghub.expense;

/** Where the backup files are kept. Failures surface as runtime exceptions. */
interface BackupStore {
    boolean configured();

    void put(String key, byte[] content);

    byte[] get(String key);

    void delete(String key);
}

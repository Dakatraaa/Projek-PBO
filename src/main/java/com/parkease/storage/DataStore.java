package com.parkease.storage;

import com.parkease.model.Transaction;
import java.io.IOException;
import java.util.List;

/**
 * Kontrak persistensi data transaksi (PRD Bagian 6.2).
 */
public interface DataStore {
    void save(List<Transaction> all) throws IOException;
    List<Transaction> load() throws IOException;
}


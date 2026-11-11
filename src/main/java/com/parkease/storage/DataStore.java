package com.parkease.storage;

import com.parkease.model.Transaction;
import java.io.IOException;
import java.util.List;

/**
 * Kontrak persistensi data transaksi (PRD Bagian 6.2).
 */
public interface DataStore {
    /** Menyimpan snapshot transaksi lengkap atau melempar {@link IOException}. */
    void save(List<Transaction> all) throws IOException;
    /** Memuat dan memvalidasi seluruh transaksi tanpa melewati baris rusak. */
    List<Transaction> load() throws IOException;
}


package com.parkease.service;

import com.parkease.model.Transaction;
import com.parkease.model.VehicleType;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Snapshot satu kendaraan aktif beserta durasi parkirnya pada saat tick.
 *
 * <p>Immutable: seluruh field final dan tidak ada setter, sehingga aman dikirim dari thread
 * updater ke EDT tanpa sinkronisasi tambahan.
 */
public final class LiveEntry {

    private final Transaction transaction;
    private final Duration duration;

    /**
     * @param transaction transaksi ACTIVE sumber data
     * @param duration    durasi parkir saat tick; tidak boleh negatif
     */
    public LiveEntry(Transaction transaction, Duration duration) {
        if (transaction == null) {
            throw new IllegalArgumentException("Transaksi wajib diisi");
        }
        if (duration == null || duration.isNegative()) {
            throw new IllegalArgumentException("Durasi tidak boleh kosong atau negatif");
        }
        this.transaction = transaction;
        this.duration = duration;
    }

    public Transaction getTransaction() {
        return transaction;
    }

    public Duration getDuration() {
        return duration;
    }

    public String getPlate() {
        return transaction.getPlate();
    }

    public VehicleType getType() {
        return transaction.getType();
    }

    public String getSlotCode() {
        return transaction.getSlotCode();
    }

    public LocalDateTime getEntryTime() {
        return transaction.getEntryTime();
    }
}

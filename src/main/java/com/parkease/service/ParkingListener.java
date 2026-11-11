package com.parkease.service;

/**
 * Listener notifikasi perubahan data transaksi/slot.
 * Hanya dipanggil setelah save berhasil dan di luar lock (PRD Bagian 6.1 & 6.2).
 */
@FunctionalInterface
public interface ParkingListener {
    /** Dipanggil sesudah perubahan berhasil disimpan dan di luar state lock. */
    void onDataChanged();
}


package com.parkease.service;

import com.parkease.model.Transaction;
import com.parkease.model.TransactionStatus;
import com.parkease.model.VehicleType;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Layanan kalkulasi statistik dan metrik parkir untuk kebutuhan Dashboard dan Ringkasan.
 * Sesuai kontrak PRD Bagian 5.2, 6.4, dan 10.
 * 
 * Aturan Bisnis Statistik:
 * - totalRevenue hanya menghitung transaksi berstatus DONE.
 * - averageDurationMinutes hanya menghitung transaksi berstatus DONE (0 jika belum ada transaksi selesai).
 * - completedCount menghitung transaksi berstatus DONE.
 * - countByType menghitung seluruh transaksi (ACTIVE dan DONE) yang dikelompokkan per jenis kendaraan.
 * - Mengambil transaksi dinamis dari Supplier tanpa penyimpanan cache lokal.
 */
public class StatisticsService {

    private final SlotAllocator slotAllocator;
    private final Supplier<List<Transaction>> allTransactionsSupplier;

    public StatisticsService(SlotAllocator slotAllocator, Supplier<List<Transaction>> allTransactionsSupplier) {
        this.slotAllocator = Objects.requireNonNull(slotAllocator, "SlotAllocator tidak boleh null");
        this.allTransactionsSupplier = Objects.requireNonNull(allTransactionsSupplier, "allTransactionsSupplier tidak boleh null");
    }

    public int totalSlots() {
        return slotAllocator.total();
    }

    public int freeSlots() {
        return slotAllocator.free();
    }

    public int usedSlots() {
        return slotAllocator.used();
    }

    public long totalRevenue() {
        List<Transaction> transactions = allTransactionsSupplier.get();
        if (transactions == null || transactions.isEmpty()) {
            return 0L;
        }

        long revenue = 0L;
        for (Transaction t : transactions) {
            if (t.getStatus() == TransactionStatus.DONE) {
                revenue += t.getFee();
            }
        }
        return revenue;
    }

    public long averageDurationMinutes() {
        List<Transaction> transactions = allTransactionsSupplier.get();
        if (transactions == null || transactions.isEmpty()) {
            return 0L;
        }

        long totalMinutes = 0L;
        long doneCount = 0L;
        LocalDateTime now = LocalDateTime.now();

        for (Transaction t : transactions) {
            if (t.getStatus() == TransactionStatus.DONE) {
                totalMinutes += t.getDuration(now).toMinutes();
                doneCount++;
            }
        }

        if (doneCount == 0L) {
            return 0L;
        }
        return totalMinutes / doneCount;
    }

    public int completedCount() {
        List<Transaction> transactions = allTransactionsSupplier.get();
        if (transactions == null || transactions.isEmpty()) {
            return 0;
        }

        int count = 0;
        for (Transaction t : transactions) {
            if (t.getStatus() == TransactionStatus.DONE) {
                count++;
            }
        }
        return count;
    }

    public Map<VehicleType, Integer> countByType() {
        Map<VehicleType, Integer> map = new EnumMap<>(VehicleType.class);
        for (VehicleType type : VehicleType.values()) {
            map.put(type, 0);
        }

        List<Transaction> transactions = allTransactionsSupplier.get();
        if (transactions != null) {
            for (Transaction t : transactions) {
                map.put(t.getType(), map.get(t.getType()) + 1);
            }
        }

        return Collections.unmodifiableMap(map);
    }
}


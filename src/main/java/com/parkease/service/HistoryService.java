package com.parkease.service;

import com.parkease.model.Transaction;
import com.parkease.model.TransactionStatus;
import com.parkease.model.VehicleType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

// untuk mencari dan menyaring riwayat transaksi
public final class HistoryService {

    // urut dari waktu masuk paling baru
    private static final Comparator<Transaction> NEWEST_FIRST =
            Comparator.comparing(Transaction::getEntryTime, Comparator.reverseOrder())
                    .thenComparing(Transaction::getId, Comparator.reverseOrder());

    // sumber data, dipanggil setiap kali mencari
    private final Supplier<List<Transaction>> allTransactions;

    public HistoryService(Supplier<List<Transaction>> allTransactions) {
        if (allTransactions == null) {
            throw new IllegalArgumentException("Sumber transaksi wajib diisi");
        }
        this.allTransactions = allTransactions;
    }

    // cari berdasarkan plat, jenis, dan status (null = semua)
    public List<Transaction> search(String keyword, VehicleType typeOrNull, TransactionStatus statusOrNull) {
        String needle = normalize(keyword);
        List<Transaction> source = allTransactions.get();

        List<Transaction> result = new ArrayList<>();
        if (source != null) {
            for (Transaction t : source) {
                if (t == null) {
                    continue;
                }
                // lewati data yang tidak sesuai filter
                if (typeOrNull != null && t.getType() != typeOrNull) {
                    continue;
                }
                if (statusOrNull != null && t.getStatus() != statusOrNull) {
                    continue;
                }
                if (!needle.isEmpty() && !t.getPlate().contains(needle)) {
                    continue;
                }
                result.add(t);
            }
        }
        result.sort(NEWEST_FIRST);
        return result;
    }

    // hapus spasi dan jadikan huruf besar
    private static String normalize(String keyword) {
        if (keyword == null) {
            return "";
        }
        return keyword.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }
}

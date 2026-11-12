package com.parkease.service;

import com.parkease.model.Transaction;
import com.parkease.model.TransactionStatus;
import com.parkease.model.VehicleType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Layanan baca-saja untuk halaman Riwayat: memfilter transaksi (ACTIVE + DONE) berdasarkan
 * plat, jenis kendaraan, dan status, lalu mengurutkan dari waktu masuk terbaru.
 *
 * <p>Sumber data berupa {@link Supplier} yang dipanggil pada SETIAP pencarian (tanpa cache),
 * sehingga hasil selalu mengikuti state terbaru {@code ParkingService.getHistory()}.
 * Kelas ini tidak mengubah data sumber maupun menyentuh Swing (lapisan terpisah dari UI).
 */
public final class HistoryService {

    private static final Comparator<Transaction> NEWEST_FIRST =
            Comparator.comparing(Transaction::getEntryTime, Comparator.reverseOrder())
                    .thenComparing(Transaction::getId, Comparator.reverseOrder());

    private final Supplier<List<Transaction>> allTransactions;

    /**
     * @param allTransactions penyedia seluruh transaksi (ACTIVE dan DONE)
     */
    public HistoryService(Supplier<List<Transaction>> allTransactions) {
        if (allTransactions == null) {
            throw new IllegalArgumentException("Sumber transaksi wajib diisi");
        }
        this.allTransactions = allTransactions;
    }

    /**
     * Mencari transaksi.
     *
     * @param keyword      potongan plat (substring, tidak peka huruf besar/kecil, spasi diabaikan);
     *                     null atau kosong berarti tanpa filter plat
     * @param typeOrNull   filter jenis kendaraan, null berarti semua jenis
     * @param statusOrNull filter status, null berarti semua status
     * @return salinan baru, diurutkan waktu masuk terbaru lebih dulu; tidak terhubung ke sumber
     */
    public List<Transaction> search(String keyword, VehicleType typeOrNull, TransactionStatus statusOrNull) {
        String needle = normalize(keyword);
        List<Transaction> source = allTransactions.get();

        List<Transaction> result = new ArrayList<>();
        if (source != null) {
            for (Transaction t : source) {
                if (t == null) {
                    continue;
                }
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

    /** Hapus semua whitespace dan ubah ke huruf kapital, sama dengan normalisasi plat. */
    private static String normalize(String keyword) {
        if (keyword == null) {
            return "";
        }
        return keyword.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }
}

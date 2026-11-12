package com.parkease.storage;

import com.parkease.model.Transaction;
import com.parkease.model.TransactionStatus;
import com.parkease.model.VehicleType;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Implementasi {@link DataStore} berbasis berkas CSV lokal (UTF-8).
 *
 * <p>Kebijakan keselamatan data (PRD v2.0 bagian 7):
 * <ul>
 *   <li>{@link #load()} bersifat STRICT: baris rusak atau konflik ACTIVE membuat
 *       load gagal dengan {@link IOException} yang memuat nomor baris. Tidak ada
 *       baris yang dilewati diam-diam dan berkas tidak pernah ditulis ulang oleh load.</li>
 *   <li>{@link #save(List)} memvalidasi snapshot, menulis ke berkas {@code .tmp} di
 *       direktori yang sama, menyalin berkas lama ke {@code .bak}, lalu mengganti
 *       berkas utama (atomic move bila didukung).</li>
 * </ul>
 *
 * <p>Kelas ini hanya mengenal format penyimpanan; aturan bisnis (tarif, alokasi)
 * tetap di service lain sehingga tanggung jawabnya tunggal (encapsulation).
 */
public final class FileDataStore implements DataStore {

    /** Header CSV yang tetap (kompatibel dengan PRD awal). */
    static final String HEADER = "id,plate,type,slotCode,entryTime,exitTime,fee,status";

    private static final int COLUMN_COUNT = 8;
    private static final String SEPARATOR = ",";

    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss").withResolverStyle(ResolverStyle.STRICT);

    private static final Pattern ID_PATTERN = Pattern.compile("^TRX-\\d{5,}$");
    private static final Pattern PLATE_PATTERN = Pattern.compile("^[A-Z]{1,2}[0-9]{1,4}[A-Z]{0,3}$");
    private static final Pattern DIGITS_PATTERN = Pattern.compile("^\\d{1,18}$");
    private static final Pattern SLOT_NUMBER_PATTERN = Pattern.compile("^\\d{2}$");

    private final Path file;

    /**
     * @param file lokasi berkas CSV, misalnya {@code data/transactions.csv}
     */
    public FileDataStore(Path file) {
        if (file == null) {
            throw new IllegalArgumentException("Path berkas wajib diisi");
        }
        this.file = file;
    }

    // ------------------------------------------------------------------ load

    /**
     * Membaca seluruh transaksi.
     *
     * @return daftar transaksi sesuai urutan berkas; kosong jika berkas belum ada atau kosong
     * @throws IOException jika berkas tidak dapat dibaca atau ada baris rusak/konflik
     *                     (pesan: "Data transaksi tidak valid pada baris [n]")
     */
    @Override
    public synchronized List<Transaction> load() throws IOException {
        if (!Files.exists(file)) {
            return new ArrayList<>();
        }
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        if (lines.isEmpty()) {
            return new ArrayList<>();
        }

        String header = stripBom(lines.get(0));
        if (!HEADER.equals(header)) {
            throw invalid(1, new IllegalArgumentException("Header CSV tidak sesuai"));
        }

        List<Transaction> result = new ArrayList<>();
        Checker checker = new Checker();
        for (int i = 1; i < lines.size(); i++) {
            int lineNo = i + 1; // nomor baris berbasis 1 pada berkas
            try {
                Transaction t = parseLine(lines.get(i));
                checker.accept(t);
                result.add(t);
            } catch (IllegalArgumentException e) {
                throw invalid(lineNo, e);
            }
        }
        return result;
    }

    private static String stripBom(String s) {
        return (!s.isEmpty() && s.charAt(0) == '\uFEFF') ? s.substring(1) : s;
    }

    private static Transaction parseLine(String line) {
        String[] c = line.split(SEPARATOR, -1);
        if (c.length != COLUMN_COUNT) {
            throw new IllegalArgumentException("Jumlah kolom harus " + COLUMN_COUNT);
        }
        try {
            VehicleType type = VehicleType.valueOf(c[2]);
            LocalDateTime entry = LocalDateTime.parse(c[4], TIME_FORMAT);
            LocalDateTime exit = c[5].isEmpty() ? null : LocalDateTime.parse(c[5], TIME_FORMAT);
            if (!DIGITS_PATTERN.matcher(c[6]).matches()) {
                throw new IllegalArgumentException("Fee harus bilangan bulat non-negatif");
            }
            long fee = Long.parseLong(c[6]);
            TransactionStatus status = TransactionStatus.valueOf(c[7]);

            // Konstruktor Transaction menormalkan ACTIVE secara diam-diam (exitTime=null, fee=0) dan
            // melempar NPE untuk DONE tanpa exitTime. Periksa nilai mentah di sini agar CSV yang
            // tidak konsisten ditolak, bukan "dibetulkan" tanpa sepengetahuan pengguna.
            if (status == TransactionStatus.ACTIVE && (exit != null || fee != 0)) {
                throw new IllegalArgumentException("ACTIVE harus tanpa exitTime dan fee 0");
            }
            if (status == TransactionStatus.DONE && exit == null) {
                throw new IllegalArgumentException("DONE wajib memiliki exitTime");
            }
            return new Transaction(c[0], c[1], type, c[3], entry, exit, fee, status);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Format waktu salah", e);
        }
        // IllegalArgumentException dari valueOf / konstruktor Transaction diteruskan apa adanya.
    }

    // ------------------------------------------------------------------ save

    /**
     * Menyimpan seluruh transaksi secara aman: validasi, tulis .tmp, backup .bak, ganti berkas.
     *
     * @throws IOException jika snapshot tidak valid atau penulisan gagal; berkas utama tetap utuh
     */
    @Override
    public synchronized void save(List<Transaction> all) throws IOException {
        if (all == null) {
            throw new IOException("Data transaksi tidak boleh null");
        }

        // 1. Validasi snapshot sebelum menyentuh disk.
        StringBuilder content = new StringBuilder(HEADER).append('\n');
        Checker checker = new Checker();
        for (int i = 0; i < all.size(); i++) {
            Transaction t = all.get(i);
            try {
                checker.accept(t);
            } catch (IllegalArgumentException e) {
                throw invalid(i + 2, e); // +2: baris 1 adalah header
            }
            content.append(toLine(t)).append('\n');
        }

        // 2. Siapkan direktori dan berkas sementara di direktori yang sama.
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path tmp = sibling(".tmp");
        Path bak = sibling(".bak");

        try {
            Files.writeString(tmp, content.toString(), StandardCharsets.UTF_8);

            // 3. Salin berkas lama ke .bak.
            if (Files.isRegularFile(file)) {
                Files.copy(file, bak, StandardCopyOption.REPLACE_EXISTING);
            }

            // 4. Ganti berkas utama.
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException e) {
            deleteQuietly(tmp); // berkas utama dibiarkan seperti semula
            throw e;
        }
    }

    private Path sibling(String suffix) {
        return file.resolveSibling(file.getFileName().toString() + suffix);
    }

    private static void deleteQuietly(Path p) {
        try {
            Files.deleteIfExists(p);
        } catch (IOException ignored) {
            // gagal membersihkan temp tidak boleh menutupi exception asli
        }
    }

    private static String toLine(Transaction t) {
        return String.join(SEPARATOR,
                t.getId(),
                t.getPlate(),
                t.getType().name(),
                t.getSlotCode(),
                t.getEntryTime().format(TIME_FORMAT),
                t.getExitTime() == null ? "" : t.getExitTime().format(TIME_FORMAT),
                Long.toString(t.getFee()),
                t.getStatus().name());
    }

    private static IOException invalid(int lineNo, Throwable cause) {
        // Pesan mengikuti PRD bagian 3.2; alasan detail ada pada cause untuk log.
        return new IOException("Data transaksi tidak valid pada baris " + lineNo, cause);
    }

    // ------------------------------------------------------- validasi bersama

    /**
     * Pemeriksa invariant per transaksi dan konsistensi antar transaksi.
     * Dipakai oleh load() dan save() agar aturan keduanya identik.
     */
    private static final class Checker {
        private final Set<String> ids = new HashSet<>();
        private final Set<String> activePlates = new HashSet<>();
        private final Set<String> activeSlots = new HashSet<>();

        void accept(Transaction t) {
            if (t == null) {
                throw new IllegalArgumentException("Transaksi null");
            }
            if (t.getId() == null || !ID_PATTERN.matcher(t.getId()).matches()) {
                throw new IllegalArgumentException("ID transaksi tidak valid");
            }
            if (t.getPlate() == null || !PLATE_PATTERN.matcher(t.getPlate()).matches()) {
                throw new IllegalArgumentException("Plat tidak valid");
            }
            if (t.getType() == null || t.getStatus() == null || t.getEntryTime() == null) {
                throw new IllegalArgumentException("Jenis, status, atau waktu masuk kosong");
            }
            checkSlotCode(t.getType(), t.getSlotCode());
            if (t.getFee() < 0) {
                throw new IllegalArgumentException("Fee negatif");
            }

            if (t.getStatus() == TransactionStatus.ACTIVE) {
                if (t.getExitTime() != null || t.getFee() != 0) {
                    throw new IllegalArgumentException("ACTIVE harus tanpa exitTime dan fee 0");
                }
                if (!activePlates.add(t.getPlate())) {
                    throw new IllegalArgumentException("ACTIVE ganda untuk plat " + t.getPlate());
                }
                if (!activeSlots.add(t.getSlotCode())) {
                    throw new IllegalArgumentException("ACTIVE ganda untuk slot " + t.getSlotCode());
                }
            } else {
                if (t.getExitTime() == null) {
                    throw new IllegalArgumentException("DONE wajib memiliki exitTime");
                }
                if (t.getExitTime().isBefore(t.getEntryTime())) {
                    throw new IllegalArgumentException("exitTime lebih awal dari entryTime");
                }
            }

            if (!ids.add(t.getId())) {
                throw new IllegalArgumentException("ID duplikat " + t.getId());
            }
        }

        private static void checkSlotCode(VehicleType type, String code) {
            String prefix = type.getSlotPrefix() + "-";
            if (code == null || !code.startsWith(prefix)) {
                throw new IllegalArgumentException("Kode slot tidak sesuai jenis kendaraan");
            }
            String number = code.substring(prefix.length());
            if (!SLOT_NUMBER_PATTERN.matcher(number).matches()) {
                throw new IllegalArgumentException("Format kode slot salah");
            }
            int n = Integer.parseInt(number);
            if (n < 1 || n > type.getCapacity()) {
                throw new IllegalArgumentException("Nomor slot di luar kapasitas");
            }
        }
    }
}

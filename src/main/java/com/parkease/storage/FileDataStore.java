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

// class untuk simpan dan baca transaksi dari file csv
public final class FileDataStore implements DataStore {

    // baris pertama csv
    static final String HEADER = "id,plate,type,slotCode,entryTime,exitTime,fee,status";

    private static final int COLUMN_COUNT = 8;
    private static final String SEPARATOR = ",";

    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss").withResolverStyle(ResolverStyle.STRICT);

    private static final Pattern ID_PATTERN = Pattern.compile("^TRX-\\d{5,}$");
    private static final Pattern PLATE_PATTERN = Pattern.compile("^[A-Z]{1,2}[0-9]{1,4}[A-Z]{0,3}$");
    private static final Pattern DIGITS_PATTERN = Pattern.compile("^\\d{1,18}$");
    private static final Pattern SLOT_NUMBER_PATTERN = Pattern.compile("^\\d{2}$");

    // lokasi file csv
    private final Path file;

    // constructor, file tidak boleh null
    public FileDataStore(Path file) {
        if (file == null) {
            throw new IllegalArgumentException("Path berkas wajib diisi");
        }
        this.file = file;
    }

    // baca semua transaksi, kalau ada baris yang salah langsung error
    @Override
    public synchronized List<Transaction> load() throws IOException {
        // file belum ada, kembalikan list kosong
        if (!Files.exists(file)) {
            return new ArrayList<>();
        }
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        if (lines.isEmpty()) {
            return new ArrayList<>();
        }

        // cek header csv
        String header = stripBom(lines.get(0));
        if (!HEADER.equals(header)) {
            throw invalid(1, new IllegalArgumentException("Header CSV tidak sesuai"));
        }

        List<Transaction> result = new ArrayList<>();
        Checker checker = new Checker();
        for (int i = 1; i < lines.size(); i++) {
            // nomor baris di file (header = baris 1)
            int lineNo = i + 1;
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

    // ubah satu baris csv jadi objek Transaction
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

            // dicek dulu karena Transaction otomatis mengubah data ACTIVE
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
    }

    // simpan semua transaksi ke file
    @Override
    public synchronized void save(List<Transaction> all) throws IOException {
        if (all == null) {
            throw new IOException("Data transaksi tidak boleh null");
        }

        // cek semua data dulu sebelum menulis ke file
        StringBuilder content = new StringBuilder(HEADER).append('\n');
        Checker checker = new Checker();
        for (int i = 0; i < all.size(); i++) {
            Transaction t = all.get(i);
            try {
                checker.accept(t);
            } catch (IllegalArgumentException e) {
                throw invalid(i + 2, e);
            }
            content.append(toLine(t)).append('\n');
        }

        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        // tulis ke file .tmp dulu, baru diganti ke file asli
        Path tmp = sibling(".tmp");
        Path bak = sibling(".bak");

        try {
            Files.writeString(tmp, content.toString(), StandardCharsets.UTF_8);

            // simpan file lama sebagai .bak
            if (Files.isRegularFile(file)) {
                Files.copy(file, bak, StandardCopyOption.REPLACE_EXISTING);
            }

            try {
                // ganti file asli dengan file baru
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException e) {
            // kalau gagal, hapus file .tmp
            deleteQuietly(tmp);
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
        }
    }

    // ubah Transaction jadi satu baris csv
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
        return new IOException("Data transaksi tidak valid pada baris " + lineNo, cause);
    }

    // class untuk cek data valid atau tidak
    private static final class Checker {
        private final Set<String> ids = new HashSet<>();
        private final Set<String> activePlates = new HashSet<>();
        private final Set<String> activeSlots = new HashSet<>();

        // cek satu transaksi, kalau salah lempar error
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

        // kode slot harus sesuai jenis kendaraan dan tidak lebih dari kapasitas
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

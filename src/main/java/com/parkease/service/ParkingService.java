package com.parkease.service;

import com.parkease.model.*;
import com.parkease.storage.DataStore;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Satu pintu mutasi transaksi dan alokasi slot parkir (PRD Bagian 6.3 dan 8.1).
 * Mengintegrasikan SlotAllocator, FeeCalculator, PlateValidator, dan DataStore secara atomik.
 */
public class ParkingService {

    private static final System.Logger LOGGER = System.getLogger(ParkingService.class.getName());

    private final SlotAllocator slots;
    private final FeeCalculator fees;
    private final PlateValidator validator;
    private final DataStore store;
    private final Clock clock;

    private final Object stateLock = new Object();
    private final Map<String, Transaction> transactions = new LinkedHashMap<>();
    private final List<ParkingListener> listeners = new CopyOnWriteArrayList<>();
    private int nextTrxNumber = 1;
    private boolean initialized;

    public ParkingService(SlotAllocator slots, FeeCalculator fees,
                          PlateValidator validator, DataStore store, Clock clock) {
        this.slots = Objects.requireNonNull(slots, "SlotAllocator tidak boleh null");
        this.fees = Objects.requireNonNull(fees, "FeeCalculator tidak boleh null");
        this.validator = Objects.requireNonNull(validator, "PlateValidator tidak boleh null");
        this.store = Objects.requireNonNull(store, "DataStore tidak boleh null");
        this.clock = Objects.requireNonNull(clock, "Clock tidak boleh null");
    }

    public Clock getClock() {
        return clock;
    }

    /**
     * Memuat data dan memulihkan slot sebelum transaksi diizinkan.
     * Pemanggilan ulang setelah sukses tidak memuat atau memulihkan data dua kali.
     * Jika load atau pemulihan slot gagal, IOException diteruskan dan mutasi tetap diblokir.
     */
    public void init() throws IOException {
        synchronized (stateLock) {
            if (initialized) {
                return;
            }
            List<Transaction> loaded = store.load();
            Map<String, Transaction> recovered = new LinkedHashMap<>();
            int maxId = 0;
            for (Transaction t : loaded) {
                recovered.put(t.getId(), t);
                int idNum = parseTrxId(t.getId());
                if (idNum > maxId) {
                    maxId = idNum;
                }
            }

            List<String> restoredCodes = new ArrayList<>();
            for (int index = 0; index < loaded.size(); index++) {
                Transaction t = loaded.get(index);
                if (t.getStatus() == TransactionStatus.ACTIVE) {
                    try {
                        slots.restore(t.getSlotCode(), t.getPlate());
                        restoredCodes.add(t.getSlotCode());
                    } catch (RuntimeException cause) {
                        IOException failure = new IOException(
                                "Data transaksi tidak valid pada baris " + (index + 2), cause);
                        for (int i = restoredCodes.size() - 1; i >= 0; i--) {
                            try {
                                slots.release(restoredCodes.get(i));
                            } catch (RuntimeException rollbackError) {
                                failure.addSuppressed(rollbackError);
                            }
                        }
                        throw failure;
                    }
                }
            }
            transactions.clear();
            transactions.putAll(recovered);
            nextTrxNumber = maxId + 1;
            initialized = true;
        }
    }

    public Transaction checkIn(String rawPlate, VehicleType type) throws ParkingException {
        return checkInInternal(rawPlate, type, null);
    }

    /** Mencatat kendaraan pada slot pilihan operator. */
    public Transaction checkIn(String rawPlate, VehicleType type, String slotCode) throws ParkingException {
        if (slotCode == null || slotCode.isBlank()) {
            throw new ParkingException("Slot parkir wajib dipilih");
        }
        return checkInInternal(rawPlate, type, slotCode);
    }

    private Transaction checkInInternal(String rawPlate, VehicleType type, String slotCode) throws ParkingException {
        Objects.requireNonNull(type, "VehicleType tidak boleh null");
        String normalizedPlate = validator.normalizeAndValidate(rawPlate);

        Transaction newTransaction;

        synchronized (stateLock) {
            requireInitialized();
            // Cek apakah kendaraan masih memiliki transaksi ACTIVE
            for (Transaction t : transactions.values()) {
                if (t.getStatus() == TransactionStatus.ACTIVE && t.getPlate().equalsIgnoreCase(normalizedPlate)) {
                    throw new ParkingException("Kendaraan dengan nomor polisi " + normalizedPlate + " masih parkir");
                }
            }

            Vehicle vehicle = VehicleFactory.create(type, normalizedPlate);
            LocalDateTime entryTime = LocalDateTime.now(clock).withNano(0);
            String trxId = String.format(Locale.ROOT, "TRX-%05d", nextTrxNumber);
            ParkingSlot allocatedSlot = slotCode == null
                    ? slots.allocate(vehicle) : slots.allocate(vehicle, slotCode);
            newTransaction = Transaction.createActive(trxId, normalizedPlate, type, allocatedSlot.getCode(), entryTime);

            transactions.put(trxId, newTransaction);

            try {
                store.save(new ArrayList<>(transactions.values()));
            } catch (IOException | RuntimeException e) {
                // Rollback transaksi dan slot jika save gagal
                transactions.remove(trxId);
                slots.release(allocatedSlot.getCode());
                throw new ParkingException("Gagal menyimpan data transaksi", e);
            }
            // ID baru hanya dikonsumsi setelah snapshot berhasil disimpan.
            nextTrxNumber++;
        }

        fireDataChanged();

        return newTransaction;
    }

    public Transaction previewCheckOut(String rawPlate) throws ParkingException {
        String normalizedPlate = validator.normalizeAndValidate(rawPlate);

        synchronized (stateLock) {
            requireInitialized();
            Transaction active = findActiveByPlate(normalizedPlate)
                    .orElseThrow(() -> new ParkingException("Kendaraan dengan nomor polisi " + normalizedPlate + " tidak ditemukan"));

            LocalDateTime now = LocalDateTime.now(clock).withNano(0);
            if (now.isBefore(active.getEntryTime())) {
                throw new ParkingException("Waktu keluar tidak boleh lebih awal dari waktu masuk");
            }

            Duration duration = Duration.between(active.getEntryTime(), now);
            Vehicle vehicle = VehicleFactory.create(active.getType(), active.getPlate());
            long fee = fees.calculate(vehicle, duration);

            return active.complete(now, fee);
        }
    }

    public Transaction checkOut(String rawPlate, long expectedFee) throws ParkingException {
        String normalizedPlate = validator.normalizeAndValidate(rawPlate);
        Transaction completed;

        synchronized (stateLock) {
            requireInitialized();
            Transaction active = findActiveByPlate(normalizedPlate)
                    .orElseThrow(() -> new ParkingException("Kendaraan dengan nomor polisi " + normalizedPlate + " tidak ditemukan"));

            LocalDateTime now = LocalDateTime.now(clock).withNano(0);
            if (now.isBefore(active.getEntryTime())) {
                throw new ParkingException("Waktu keluar tidak boleh lebih awal dari waktu masuk");
            }

            Duration duration = Duration.between(active.getEntryTime(), now);
            Vehicle vehicle = VehicleFactory.create(active.getType(), active.getPlate());
            long currentFee = fees.calculate(vehicle, duration);

            if (currentFee != expectedFee) {
                throw new ParkingException("Biaya parkir berubah. Silakan pratinjau ulang");
            }

            completed = active.complete(now, currentFee);
            transactions.put(completed.getId(), completed);

            try {
                store.save(new ArrayList<>(transactions.values()));
            } catch (IOException | RuntimeException e) {
                // Rollback state ke ACTIVE
                transactions.put(active.getId(), active);
                throw new ParkingException("Gagal menyimpan data transaksi", e);
            }
            // Setelah save sukses, jangan rollback transaksi yang sudah tersimpan.
            slots.release(active.getSlotCode());
        }

        fireDataChanged();

        return completed;
    }

    public Optional<Transaction> findActive(String rawPlate) {
        try {
            String normalized = validator.normalizeAndValidate(rawPlate);
            synchronized (stateLock) {
                return findActiveByPlate(normalized);
            }
        } catch (ParkingException e) {
            return Optional.empty();
        }
    }

    private Optional<Transaction> findActiveByPlate(String normalizedPlate) {
        for (Transaction t : transactions.values()) {
            if (t.getStatus() == TransactionStatus.ACTIVE && t.getPlate().equalsIgnoreCase(normalizedPlate)) {
                return Optional.of(t);
            }
        }
        return Optional.empty();
    }

    public List<Transaction> getActiveTransactions() {
        synchronized (stateLock) {
            List<Transaction> active = new ArrayList<>();
            for (Transaction t : transactions.values()) {
                if (t.getStatus() == TransactionStatus.ACTIVE) {
                    active.add(t);
                }
            }
            return List.copyOf(active);
        }
    }

    public List<Transaction> getHistory() {
        synchronized (stateLock) {
            return List.copyOf(transactions.values());
        }
    }

    public List<ParkingSlot> getAllSlots() {
        synchronized (stateLock) {
            return slots.getAllSlots();
        }
    }

    /**
     * Mengembalikan kalkulator tarif parkir yang digunakan layanan.
     */
    public FeeCalculator getFeeCalculator() {
        return fees;
    }

    /**
     * Menghapus seluruh riwayat transaksi yang sudah nonaktif/selesai (status != ACTIVE).
     * Transaksi yang masih aktif parkir dan slot yang ditempati tetap aman dipertahankan.
     * @return jumlah transaksi nonaktif yang dihapus
     */
    public int clearInactiveTransactions() throws ParkingException {
        int removedCount = 0;
        synchronized (stateLock) {
            requireInitialized();
            List<Transaction> remaining = new ArrayList<>();
            for (Transaction t : transactions.values()) {
                if (t.getStatus() == TransactionStatus.ACTIVE) {
                    remaining.add(t);
                } else {
                    removedCount++;
                }
            }
            if (removedCount == 0) {
                return 0;
            }
            try {
                store.save(remaining);
            } catch (IOException | RuntimeException e) {
                throw new ParkingException("Gagal menghapus riwayat transaksi nonaktif", e);
            }
            transactions.clear();
            for (Transaction t : remaining) {
                transactions.put(t.getId(), t);
            }
        }
        fireDataChanged();
        return removedCount;
    }

    private void requireInitialized() throws ParkingException {
        if (!initialized) {
            throw new ParkingException("Layanan parkir belum berhasil diinisialisasi");
        }
    }

    /**
     * Mendaftarkan callback sinkron pada thread pemanggil, setelah save dan di luar lock.
     * Callback yang mengubah Swing wajib meneruskan pekerjaan ke EDT.
     */
    public void addListener(ParkingListener listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    private void fireDataChanged() {
        // Listener dipanggil di luar stateLock untuk mencegah deadlock (PRD Bagian 6.1 & 8.1)
        for (ParkingListener listener : listeners) {
            try {
                listener.onDataChanged();
            } catch (RuntimeException error) {
                // Jangan biarkan exception listener menghentikan listener lain
                LOGGER.log(System.Logger.Level.WARNING, "Listener parkir gagal memperbarui data", error);
            }
        }
    }

    private int parseTrxId(String id) {
        try {
            if (id != null && id.startsWith("TRX-")) {
                return Integer.parseInt(id.substring(4));
            }
        } catch (NumberFormatException ignored) {
        }
        return 0;
    }
}


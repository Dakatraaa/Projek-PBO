package com.parkease.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Entitas transaksi parkir yang bersifat immutable.
 * Setiap penyelesaian transaksi menghasilkan objek baru lewat complete(exitTime, fee).
 */
public final class Transaction {
    private final String id;
    private final String plate;
    private final VehicleType type;
    private final String slotCode;
    private final LocalDateTime entryTime;
    private final LocalDateTime exitTime; // null for ACTIVE
    private final long fee;               // 0 for ACTIVE, >= 0 for DONE
    private final TransactionStatus status;

    /** Membuat snapshot transaksi dan memvalidasi invariant status serta waktu. */
    public Transaction(String id, String plate, VehicleType type, String slotCode,
                       LocalDateTime entryTime, LocalDateTime exitTime, long fee,
                       TransactionStatus status) {
        this.id = Objects.requireNonNull(id, "ID transaksi tidak boleh null");
        this.plate = Objects.requireNonNull(plate, "Plat tidak boleh null");
        this.type = Objects.requireNonNull(type, "VehicleType tidak boleh null");
        this.slotCode = Objects.requireNonNull(slotCode, "Kode slot tidak boleh null");
        this.entryTime = Objects.requireNonNull(entryTime, "Waktu masuk tidak boleh null");
        this.status = Objects.requireNonNull(status, "Status transaksi tidak boleh null");

        if (id.isBlank() || plate.isBlank() || slotCode.isBlank()) {
            throw new IllegalArgumentException("ID, plat, dan kode slot wajib diisi");
        }
        if (status == TransactionStatus.ACTIVE && (exitTime != null || fee != 0L)) {
            throw new IllegalArgumentException("Transaksi ACTIVE tidak boleh memiliki waktu keluar atau biaya");
        }
        if (status == TransactionStatus.DONE) {
            Objects.requireNonNull(exitTime, "Waktu keluar wajib diisi untuk transaksi DONE");
            if (exitTime.isBefore(entryTime)) {
                throw new IllegalArgumentException("Waktu keluar tidak boleh lebih awal dari waktu masuk");
            }
            if (fee < 0L) {
                throw new IllegalArgumentException("Biaya parkir tidak boleh negatif: " + fee);
            }
        }
        this.exitTime = exitTime;
        this.fee = fee;
    }

    /** Membuat transaksi aktif yang belum memiliki waktu keluar atau biaya. */
    public static Transaction createActive(String id, String plate, VehicleType type,
                                           String slotCode, LocalDateTime entryTime) {
        return new Transaction(id, plate, type, slotCode, entryTime, null, 0L, TransactionStatus.ACTIVE);
    }

    /** Menghasilkan snapshot DONE baru dari transaksi ACTIVE ini. */
    public Transaction complete(LocalDateTime exitTime, long fee) {
        if (!isActive()) {
            throw new IllegalStateException("Transaksi sudah selesai");
        }
        return new Transaction(this.id, this.plate, this.type, this.slotCode, this.entryTime, exitTime, fee, TransactionStatus.DONE);
    }

    /** Menghitung durasi sampai waktu keluar atau waktu acuan untuk transaksi aktif. */
    public Duration getDuration(LocalDateTime now) {
        Objects.requireNonNull(now, "Waktu acuan (now) tidak boleh null");
        LocalDateTime end = (this.exitTime != null) ? this.exitTime : now;
        if (end.isBefore(this.entryTime)) {
            return Duration.ZERO;
        }
        return Duration.between(this.entryTime, end);
    }

    /** Mengembalikan ID transaksi. */
    public String getId() {
        return id;
    }

    /** Mengembalikan nomor polisi. */
    public String getPlate() {
        return plate;
    }

    /** Mengembalikan jenis kendaraan. */
    public VehicleType getType() {
        return type;
    }

    /** Mengembalikan kode slot. */
    public String getSlotCode() {
        return slotCode;
    }

    /** Mengembalikan waktu masuk. */
    public LocalDateTime getEntryTime() {
        return entryTime;
    }

    /** Mengembalikan waktu keluar, atau {@code null} saat aktif. */
    public LocalDateTime getExitTime() {
        return exitTime;
    }

    /** Mengembalikan biaya dalam Rupiah. */
    public long getFee() {
        return fee;
    }

    /** Mengembalikan status transaksi. */
    public TransactionStatus getStatus() {
        return status;
    }

    /** Menyatakan apakah transaksi masih aktif. */
    public boolean isActive() {
        return status == TransactionStatus.ACTIVE;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Transaction that)) return false;
        return fee == that.fee &&
                id.equals(that.id) &&
                plate.equals(that.plate) &&
                type == that.type &&
                slotCode.equals(that.slotCode) &&
                entryTime.equals(that.entryTime) &&
                Objects.equals(exitTime, that.exitTime) &&
                status == that.status;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, plate, type, slotCode, entryTime, exitTime, fee, status);
    }

    @Override
    public String toString() {
        return "Transaction{" +
                "id='" + id + '\'' +
                ", plate='" + plate + '\'' +
                ", type=" + type +
                ", slotCode='" + slotCode + '\'' +
                ", entryTime=" + entryTime +
                ", exitTime=" + exitTime +
                ", fee=" + fee +
                ", status=" + status +
                '}';
    }
}


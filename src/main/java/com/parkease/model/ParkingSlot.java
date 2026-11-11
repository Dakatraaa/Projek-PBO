package com.parkease.model;

import java.util.Objects;
import java.util.Optional;

/**
 * Representasi slot parkir yang bersifat immutable final.
 * State perubahan ditangani oleh allocator melalui penggantian snapshot baru (PRD Bagian 1.1 & 6.1).
 */
public final class ParkingSlot {
    private final String code;
    private final VehicleType type;
    private final String plate; // nullable

    /** Membuat snapshot slot dengan plat {@code null} saat kosong. */
    public ParkingSlot(String code, VehicleType type, String plate) {
        this.code = Objects.requireNonNull(code, "Kode slot tidak boleh null");
        this.type = Objects.requireNonNull(type, "VehicleType tidak boleh null");
        if (code.isBlank() || (plate != null && plate.isBlank())) {
            throw new IllegalArgumentException("Kode slot wajib diisi dan plat terisi tidak boleh kosong");
        }
        this.plate = plate;
    }

    /** Membuat snapshot slot kosong. */
    public ParkingSlot(String code, VehicleType type) {
        this(code, type, null);
    }

    /** Mengembalikan kode slot. */
    public String getCode() {
        return code;
    }

    /** Mengembalikan jenis kendaraan yang dapat memakai slot. */
    public VehicleType getType() {
        return type;
    }

    /** Mengembalikan plat yang menempati slot, atau {@code null}. */
    public String getPlate() {
        return plate;
    }

    /** Menyatakan apakah slot ditempati kendaraan. */
    public boolean isOccupied() {
        return plate != null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ParkingSlot that)) return false;
        return code.equals(that.code) && type == that.type && Objects.equals(plate, that.plate);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code, type, plate);
    }

    @Override
    public String toString() {
        return "ParkingSlot{" +
                "code='" + code + '\'' +
                ", type=" + type +
                ", plate='" + plate + '\'' +
                ", occupied=" + isOccupied() +
                '}';
    }
}


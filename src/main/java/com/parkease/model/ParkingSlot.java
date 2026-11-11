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

    public ParkingSlot(String code, VehicleType type, String plate) {
        this.code = Objects.requireNonNull(code, "Kode slot tidak boleh null");
        this.type = Objects.requireNonNull(type, "VehicleType tidak boleh null");
        this.plate = plate;
    }

    public ParkingSlot(String code, VehicleType type) {
        this(code, type, null);
    }

    public String getCode() {
        return code;
    }

    public VehicleType getType() {
        return type;
    }

    public String getPlate() {
        return plate;
    }

    public boolean isOccupied() {
        return plate != null && !plate.isBlank();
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


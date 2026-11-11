package com.parkease.model;

import java.util.Objects;

/**
 * Factory pattern untuk pembuatan objek turunan Vehicle.
 */
public final class VehicleFactory {
    private VehicleFactory() {
        // Utility / factory class
    }

    /** Membuat subclass kendaraan sesuai tipe dan plat yang telah dinormalisasi. */
    public static Vehicle create(VehicleType type, String plate) {
        Objects.requireNonNull(type, "VehicleType tidak boleh null");
        Objects.requireNonNull(plate, "Plat tidak boleh null");
        return switch (type) {
            case MOTOR -> new MotorVehicle(plate);
            case MOBIL -> new CarVehicle(plate);
            case TRUK -> new TruckVehicle(plate);
        };
    }
}


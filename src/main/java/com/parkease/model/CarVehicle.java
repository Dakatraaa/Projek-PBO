package com.parkease.model;

/**
 * Representasi konkret kendaraan jenis Mobil.
 */
public class CarVehicle extends Vehicle {
    /** Membuat kendaraan mobil. */
    public CarVehicle(String plate) {
        super(plate);
    }

    /** {@inheritDoc} */
    @Override
    public VehicleType getType() {
        return VehicleType.MOBIL;
    }
}


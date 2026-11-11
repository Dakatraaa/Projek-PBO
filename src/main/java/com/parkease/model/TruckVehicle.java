package com.parkease.model;

/**
 * Representasi konkret kendaraan jenis Truk.
 */
public class TruckVehicle extends Vehicle {
    /** Membuat kendaraan truk. */
    public TruckVehicle(String plate) {
        super(plate);
    }

    /** {@inheritDoc} */
    @Override
    public VehicleType getType() {
        return VehicleType.TRUK;
    }
}


package com.parkease.model;

/**
 * Representasi konkret kendaraan jenis Truk.
 */
public class TruckVehicle extends Vehicle {
    public TruckVehicle(String plate) {
        super(plate);
    }

    @Override
    public VehicleType getType() {
        return VehicleType.TRUK;
    }
}


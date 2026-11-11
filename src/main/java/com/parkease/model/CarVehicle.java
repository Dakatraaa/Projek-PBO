package com.parkease.model;

/**
 * Representasi konkret kendaraan jenis Mobil.
 */
public class CarVehicle extends Vehicle {
    public CarVehicle(String plate) {
        super(plate);
    }

    @Override
    public VehicleType getType() {
        return VehicleType.MOBIL;
    }
}


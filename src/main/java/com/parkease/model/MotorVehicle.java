package com.parkease.model;

/**
 * Representasi konkret kendaraan jenis Motor.
 */
public class MotorVehicle extends Vehicle {
    /** Membuat kendaraan motor. */
    public MotorVehicle(String plate) {
        super(plate);
    }

    /** {@inheritDoc} */
    @Override
    public VehicleType getType() {
        return VehicleType.MOTOR;
    }
}


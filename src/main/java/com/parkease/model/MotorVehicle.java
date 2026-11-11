package com.parkease.model;

/**
 * Representasi konkret kendaraan jenis Motor.
 */
public class MotorVehicle extends Vehicle {
    public MotorVehicle(String plate) {
        super(plate);
    }

    @Override
    public VehicleType getType() {
        return VehicleType.MOTOR;
    }
}


package com.parkease.model;

import java.util.Objects;

/**
 * Kelas abstrak dasar untuk entitas Kendaraan.
 */
public abstract class Vehicle {
    private final String plate;

    public Vehicle(String plate) {
        this.plate = Objects.requireNonNull(plate, "Plat tidak boleh null");
    }

    public String getPlate() {
        return plate;
    }

    public abstract VehicleType getType();

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Vehicle other)) return false;
        return plate.equals(other.plate) && getType() == other.getType();
    }

    @Override
    public int hashCode() {
        return Objects.hash(plate, getType());
    }

    @Override
    public String toString() {
        return getType().getLabel() + " [" + plate + "]";
    }
}


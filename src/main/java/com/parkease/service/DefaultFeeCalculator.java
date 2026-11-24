package com.parkease.service;

import com.parkease.model.Vehicle;
import com.parkease.model.VehicleType;

import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Implementasi kalkulator tarif parkir standar sesuai PRD Bagian 5.1 & 6.2.
 * Mendukung konfigurasi tarif dinamis oleh owner dengan default sesuai spesifikasi awal.
 */
public class DefaultFeeCalculator implements FeeCalculator {

    private final Map<VehicleType, Long> firstHourRates = new EnumMap<>(VehicleType.class);
    private final Map<VehicleType, Long> hourlyRates = new EnumMap<>(VehicleType.class);

    public DefaultFeeCalculator() {
        resetToDefaults();
    }

    /**
     * Mengembalikan tarif ke nilai default sesuai spesifikasi PRD v2.0.
     */
    public synchronized void resetToDefaults() {
        for (VehicleType vt : VehicleType.values()) {
            firstHourRates.put(vt, vt.getFirstHourRate());
            hourlyRates.put(vt, vt.getHourlyRate());
        }
    }

    /**
     * Memperbarui tarif parkir untuk jenis kendaraan tertentu.
     */
    public synchronized void setRate(VehicleType type, long firstHourRate, long hourlyRate) {
        Objects.requireNonNull(type, "VehicleType tidak boleh null");
        if (firstHourRate < 0 || hourlyRate < 0) {
            throw new IllegalArgumentException("Tarif parkir tidak boleh bernilai negatif");
        }
        firstHourRates.put(type, firstHourRate);
        hourlyRates.put(type, hourlyRate);
    }

    /**
     * Mengembalikan tarif jam pertama untuk jenis kendaraan tertentu.
     */
    public synchronized long getFirstHourRate(VehicleType type) {
        Objects.requireNonNull(type, "VehicleType tidak boleh null");
        return firstHourRates.getOrDefault(type, type.getFirstHourRate());
    }

    /**
     * Mengembalikan tarif tiap jam berikutnya untuk jenis kendaraan tertentu.
     */
    public synchronized long getHourlyRate(VehicleType type) {
        Objects.requireNonNull(type, "VehicleType tidak boleh null");
        return hourlyRates.getOrDefault(type, type.getHourlyRate());
    }

    @Override
    public long calculate(Vehicle vehicle, Duration duration) {
        Objects.requireNonNull(vehicle, "Vehicle tidak boleh null");
        Objects.requireNonNull(duration, "Duration tidak boleh null");

        long seconds = duration.getSeconds();
        // jam tagihan = max(1, ceil(detik / 3600))
        // Pembulatan ke atas dengan aritmetika integer: (seconds + 3599) / 3600 untuk seconds > 0
        long billableHours;
        if (seconds <= 0) {
            billableHours = 1L;
        } else {
            billableHours = Math.max(1L, (seconds + 3599L) / 3600L);
        }

        VehicleType type = vehicle.getType();
        return getFirstHourRate(type) + (billableHours - 1L) * getHourlyRate(type);
    }
}

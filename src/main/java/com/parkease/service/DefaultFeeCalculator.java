package com.parkease.service;

import com.parkease.model.Vehicle;
import com.parkease.model.VehicleType;

import java.time.Duration;
import java.util.Objects;

/**
 * Implementasi kalkulator tarif parkir standar sesuai PRD Bagian 3 dan 5.1.
 * 
 * Aturan Bisnis:
 * - Jam tagihan = max(1, ceil(detik / 3600))
 * - Biaya = tarif jam pertama + (jam tagihan - 1) * tarif jam berikutnya
 * - Menggunakan aritmetika integer tanpa pembulatan desimal (long Rupiah).
 * - Tarif diambil dari VehicleType sebagai SATU sumber konfigurasi.
 */
public class DefaultFeeCalculator implements FeeCalculator {

    @Override
    public long calculate(Vehicle vehicle, Duration duration) {
        Objects.requireNonNull(vehicle, "Vehicle tidak boleh null");
        Objects.requireNonNull(duration, "Duration tidak boleh null");

        long seconds = duration.getSeconds();
        // Sesuai rumus PRD: jam tagihan = max(1, ceil(detik / 3600))
        // Pembulatan ke atas dengan aritmetika integer: (seconds + 3599) / 3600 untuk seconds > 0
        long billableHours;
        if (seconds <= 0) {
            billableHours = 1L;
        } else {
            billableHours = Math.max(1L, (seconds + 3599L) / 3600L);
        }

        VehicleType type = vehicle.getType();
        return type.getFirstHourRate() + (billableHours - 1L) * type.getHourlyRate();
    }
}


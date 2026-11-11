package com.parkease.service;

import com.parkease.model.Vehicle;
import java.time.Duration;

/**
 * Kontrak kalkulasi tarif parkir berdasarkan jenis kendaraan dan durasi (PRD Bagian 6.2).
 */
public interface FeeCalculator {
    /** Menghitung biaya Rupiah dari jenis kendaraan dan durasi aktual. */
    long calculate(Vehicle vehicle, Duration duration);
}


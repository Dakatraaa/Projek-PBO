package com.parkease.service;

import com.parkease.model.Vehicle;
import java.time.Duration;

// kalkulasi tarif parkir berdasarkan jenis kendaraan dan durasi
public interface FeeCalculator {
    long calculate(Vehicle vehicle, Duration duration);
}
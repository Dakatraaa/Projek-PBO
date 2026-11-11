package com.parkease.service;

import com.parkease.model.ParkingException;

/**
 * Kontrak validasi dan normalisasi plat nomor polisi (PRD Bagian 6.2).
 */
public interface PlateValidator {
    String normalizeAndValidate(String raw) throws ParkingException;
}


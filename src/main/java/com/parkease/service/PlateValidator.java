package com.parkease.service;

import com.parkease.model.ParkingException;

/**
 * Kontrak validasi dan normalisasi plat nomor polisi (PRD Bagian 6.2).
 */
public interface PlateValidator {
    /** Menghapus whitespace, mengubah ke kapital, lalu memvalidasi nomor polisi. */
    String normalizeAndValidate(String raw) throws ParkingException;
}


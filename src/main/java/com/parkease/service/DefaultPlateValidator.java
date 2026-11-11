package com.parkease.service;

import com.parkease.model.ParkingException;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Implementasi standar PlateValidator sesuai PRD Bagian 3.1 dan 3.2.
 * Menangani normalisasi whitespace, standardisasi huruf besar Locale.ROOT,
 * dan validasi regex format nomor polisi Indonesia: ^[A-Z]{1,2}[0-9]{1,4}[A-Z]{0,3}$
 */
public class DefaultPlateValidator implements PlateValidator {

    private static final Pattern PLATE_PATTERN = Pattern.compile("^[A-Z]{1,2}[0-9]{1,4}[A-Z]{0,3}$");

    @Override
    public String normalizeAndValidate(String raw) throws ParkingException {
        if (raw == null) {
            throw new ParkingException("Nomor polisi wajib diisi");
        }

        // Hapus semua whitespace (\s+) dan ubah ke huruf kapital Locale.ROOT
        String normalized = raw.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);

        if (normalized.isEmpty()) {
            throw new ParkingException("Nomor polisi wajib diisi");
        }

        if (!PLATE_PATTERN.matcher(normalized).matches()) {
            throw new ParkingException("Format nomor polisi tidak valid");
        }

        return normalized;
    }
}


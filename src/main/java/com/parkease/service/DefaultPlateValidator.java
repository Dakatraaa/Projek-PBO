package com.parkease.service;

import com.parkease.model.ParkingException;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Implementasi standar PlateValidator sesuai PRD Bagian 3.1 dan 3.2.
 * Menangani normalisasi whitespace, standardisasi huruf besar Locale.ROOT,
 * dan validasi format serta kode wilayah nomor polisi Indonesia.
 */
public class DefaultPlateValidator implements PlateValidator {

    private static final Pattern PLATE_PATTERN = Pattern.compile("^([A-Z]{1,2})[0-9]{1,4}[A-Z]{0,3}$");
    // Lampiran D Keputusan Kakorlantas Kep/60/IV/2023 memuat PH;
    // pemberitahuan Polri 2024 menyebut kode Papua Tengah yang digunakan kini PT.
    private static final Set<String> REGION_CODES = Set.of(
            "A", "B", "D", "E", "F", "G", "H", "K", "L", "M", "N", "P", "R", "S", "T", "W", "Z",
            "AA", "AB", "AD", "AE", "AG",
            "BA", "BB", "BD", "BE", "BG", "BH", "BK", "BL", "BM", "BN", "BP",
            "DA", "DB", "DC", "DD", "DE", "DG", "DH", "DK", "DL", "DM", "DN", "DP", "DR", "DT", "DW",
            "EA", "EB", "ED",
            "KB", "KH", "KN", "KT", "KU",
            "PA", "PB", "PG", "PH", "PS", "PT", "PY");

    /** Menormalisasi plat dan menolak format atau kode wilayah yang tidak dikenal. */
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

        Matcher matcher = PLATE_PATTERN.matcher(normalized);
        if (!matcher.matches() || !REGION_CODES.contains(matcher.group(1))) {
            throw new ParkingException("Format nomor polisi tidak valid");
        }

        return normalized;
    }
}


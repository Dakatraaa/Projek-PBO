package com.parkease.util;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.Locale;

/**
 * Utilitas pemformatan teks, mata uang Rupiah, durasi, dan tanggal/waktu
 * untuk antarmuka pengguna ParkEase (PRD Bagian 3, 7.1, 9, dan 12).
 */
public final class Formatter {

    public static final DateTimeFormatter ISO_FORMATTER = DateTimeFormatter
            .ofPattern("uuuu-MM-dd'T'HH:mm:ss", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);
    public static final DateTimeFormatter DISPLAY_DATETIME = DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm:ss", Locale.ROOT);
    public static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT);

    private Formatter() {
        // Utility class: mencegah instansiasi
    }

    /**
     * Memformat nominal angka ke format Rupiah standar Indonesia.
     * Contoh: 11000 -> "Rp11.000", 0 -> "Rp0", 2000 -> "Rp2.000".
     */
    public static String formatRupiah(long amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator('.');
        symbols.setMonetaryDecimalSeparator(',');

        DecimalFormat df = new DecimalFormat("#,##0", symbols);
        return "Rp" + df.format(amount);
    }

    /**
     * Memformat objek Duration menjadi representasi jam:menit:detik (HH:mm:ss).
     * Contoh: Duration 2 jam 10 menit 5 detik -> "02:10:05".
     */
    public static String formatDurationHms(Duration duration) {
        if (duration == null || duration.isNegative()) {
            return "00:00:00";
        }
        long totalSeconds = duration.getSeconds();
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        return String.format(Locale.ROOT, "%02d:%02d:%02d", hours, minutes, seconds);
    }

    /**
     * Memformat objek Duration menjadi teks deskriptif yang ramah pengguna.
     * Contoh:
     * - 0 detik -> "0 dtk"
     * - 45 detik -> "45 dtk"
     * - 5 menit 0 detik -> "5 mnt"
     * - 2 jam 10 menit 0 detik -> "2 jam 10 mnt"
     * - 2 jam 10 menit 5 detik -> "2 jam 10 mnt 5 dtk"
     */
    public static String formatDurationDescriptive(Duration duration) {
        if (duration == null || duration.isNegative() || duration.isZero()) {
            return "0 dtk";
        }

        long totalSeconds = duration.getSeconds();
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;

        StringBuilder sb = new StringBuilder();
        if (hours > 0) {
            sb.append(hours).append(" jam ");
        }
        if (minutes > 0) {
            sb.append(minutes).append(" mnt ");
        }
        if (seconds > 0 || sb.isEmpty()) {
            sb.append(seconds).append(" dtk");
        }
        return sb.toString().trim();
    }

    /**
     * Memformat waktu transaksi ke format ISO CSV yyyy-MM-dd'T'HH:mm:ss (PRD Bagian 7.1).
     */
    public static String formatIso(LocalDateTime dateTime) {
        if (dateTime == null) {
            return "";
        }
        return dateTime.format(ISO_FORMATTER);
    }

    /**
     * Memformat waktu transaksi ke format tampilan UI dd/MM/yyyy HH:mm:ss.
     */
    public static String formatDisplay(LocalDateTime dateTime) {
        if (dateTime == null) {
            return "-";
        }
        return dateTime.format(DISPLAY_DATETIME);
    }

    /**
     * Melakukan parsing string ISO yyyy-MM-dd'T'HH:mm:ss kembali ke LocalDateTime.
     * Input kosong menghasilkan null; tanggal atau jam tidak valid ditolak secara strict.
     */
    public static LocalDateTime parseIso(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return LocalDateTime.parse(text.trim(), ISO_FORMATTER);
    }
}


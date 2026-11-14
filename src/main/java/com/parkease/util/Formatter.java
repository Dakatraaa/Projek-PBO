package com.parkease.util;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

// Utilitas pemformatan teks, mata uang Rupiah, durasi, dan tanggal/waktu
public final class Formatter {

    public static final DateTimeFormatter ISO_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    public static final DateTimeFormatter DISPLAY_DATETIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    public static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private Formatter() {
        // mencegah instansiasi
    }

    // Memformat nominal angka ke format Rupiah standar Indonesia
    public static String formatRupiah(long amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(new Locale("id", "ID"));
        symbols.setGroupingSeparator('.');
        symbols.setMonetaryDecimalSeparator(',');

        DecimalFormat df = new DecimalFormat("#,##0", symbols);
        return "Rp" + df.format(amount);
    }

    // Memformat objek Duration menjadi representasi jam:menit:detik (HH:mm:ss)
    public static String formatDurationHms(Duration duration) {
        if (duration == null || duration.isNegative()) {
            return "00:00:00";
        }
        long totalSeconds = duration.getSeconds();
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        return String.format("%02d:%02d:%02d", hours, minutes, seconds);
    }

    // Memformat objek Duration menjadi teks deskriptif yang ramah pengguna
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

    // Memformat waktu transaksi ke format ISO CSV yyyy-MM-dd'T'HH:mm:ss
    public static String formatIso(LocalDateTime dateTime) {
        if (dateTime == null) {
            return "";
        }
        return dateTime.format(ISO_FORMATTER);
    }

    // Memformat waktu transaksi ke format tampilan UI dd/MM/yyyy HH:mm:ss
    public static String formatDisplay(LocalDateTime dateTime) {
        if (dateTime == null) {
            return "-";
        }
        return dateTime.format(DISPLAY_DATETIME);
    }

    // Melakukan parsing string ISO yyyy-MM-dd'T'HH:mm:ss kembali ke LocalDateTime
    public static LocalDateTime parseIso(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return LocalDateTime.parse(text.trim(), ISO_FORMATTER);
    }
}

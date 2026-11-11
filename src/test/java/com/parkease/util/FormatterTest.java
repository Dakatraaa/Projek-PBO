package com.parkease.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Unit Test Formatter")
class FormatterTest {

    @Test
    @DisplayName("Format mata uang Rupiah dengan pemisah ribuan titik")
    void testFormatRupiah() {
        assertEquals("Rp0", Formatter.formatRupiah(0));
        assertEquals("Rp2.000", Formatter.formatRupiah(2_000));
        assertEquals("Rp5.000", Formatter.formatRupiah(5_000));
        assertEquals("Rp11.000", Formatter.formatRupiah(11_000));
        assertEquals("Rp128.000", Formatter.formatRupiah(128_000));
        assertEquals("Rp1.500.000", Formatter.formatRupiah(1_500_000));
    }

    @Test
    @DisplayName("Format durasi HH:mm:ss")
    void testFormatDurationHms() {
        assertEquals("00:00:00", Formatter.formatDurationHms(null));
        assertEquals("00:00:00", Formatter.formatDurationHms(Duration.ZERO));
        assertEquals("00:00:00", Formatter.formatDurationHms(Duration.ofSeconds(-50)));
        assertEquals("00:00:45", Formatter.formatDurationHms(Duration.ofSeconds(45)));
        assertEquals("00:05:00", Formatter.formatDurationHms(Duration.ofMinutes(5)));
        assertEquals("02:10:05", Formatter.formatDurationHms(Duration.ofHours(2).plusMinutes(10).plusSeconds(5)));
        assertEquals("25:00:01", Formatter.formatDurationHms(Duration.ofHours(25).plusSeconds(1)));
    }

    @Test
    @DisplayName("Format durasi deskriptif teks")
    void testFormatDurationDescriptive() {
        assertEquals("0 dtk", Formatter.formatDurationDescriptive(null));
        assertEquals("0 dtk", Formatter.formatDurationDescriptive(Duration.ZERO));
        assertEquals("0 dtk", Formatter.formatDurationDescriptive(Duration.ofSeconds(-10)));
        assertEquals("45 dtk", Formatter.formatDurationDescriptive(Duration.ofSeconds(45)));
        assertEquals("5 mnt", Formatter.formatDurationDescriptive(Duration.ofMinutes(5)));
        assertEquals("2 jam 10 mnt", Formatter.formatDurationDescriptive(Duration.ofHours(2).plusMinutes(10)));
        assertEquals("2 jam 10 mnt 5 dtk", Formatter.formatDurationDescriptive(Duration.ofHours(2).plusMinutes(10).plusSeconds(5)));
    }

    @Test
    @DisplayName("Format dan parsing ISO DateTime yyyy-MM-dd'T'HH:mm:ss")
    void testIsoFormatAndParse() {
        LocalDateTime time = LocalDateTime.of(2026, 11, 10, 8, 30, 45);
        String iso = Formatter.formatIso(time);
        assertEquals("2026-11-10T08:30:45", iso);

        LocalDateTime parsed = Formatter.parseIso(iso);
        assertEquals(time, parsed);

        assertEquals("", Formatter.formatIso(null));
        assertNull(Formatter.parseIso(null));
        assertNull(Formatter.parseIso("   "));
    }

    @Test
    @DisplayName("Format tampilan tanggal/waktu pada UI")
    void testFormatDisplay() {
        LocalDateTime time = LocalDateTime.of(2026, 11, 10, 8, 30, 0);
        assertEquals("10/11/2026 08:30:00", Formatter.formatDisplay(time));
        assertEquals("-", Formatter.formatDisplay(null));
    }
}


package com.parkease.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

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

    @Test
    void rupiahPreservesLongPrecision() {
        assertEquals("Rp9.223.372.036.854.775.807", Formatter.formatRupiah(Long.MAX_VALUE));
        assertEquals("Rp-9.223.372.036.854.775.808", Formatter.formatRupiah(Long.MIN_VALUE));
        assertEquals("Rp9.007.199.254.740.993", Formatter.formatRupiah(9_007_199_254_740_993L));
    }

    @Test
    void outputIsStableWhenDefaultLocaleUsesDifferentDigits() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-EG"));
            assertEquals("Rp11.000", Formatter.formatRupiah(11_000L));
            assertEquals("02:10:05", Formatter.formatDurationHms(Duration.ofSeconds(7805)));
            assertEquals("2 jam 10 mnt 5 dtk", Formatter.formatDurationDescriptive(Duration.ofSeconds(7805)));
            LocalDateTime date = LocalDateTime.of(2026, 11, 10, 8, 30, 45);
            assertEquals("2026-11-10T08:30:45", Formatter.formatIso(date));
            assertEquals(date, Formatter.parseIso("2026-11-10T08:30:45"));
            assertEquals("10/11/2026 08:30:45", Formatter.formatDisplay(date));
        } finally {
            Locale.setDefault(previous);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "2026-02-29T08:30:00", "2026-02-30T08:30:00", "2026-04-31T08:30:00",
            "2026-13-01T08:30:00", "2026-11-10T24:00:00", "2026-11-10T08:60:00",
            "2026-11-10T08:30:60", "2026-11-10T08:30", "2026-11-10T08:30:00.123",
            "2026-11-10T08:30:00Z", "10/11/2026 08:30:00"
    })
    void invalidIsoDateOrShapeIsRejected(String text) {
        assertThrows(DateTimeParseException.class, () -> Formatter.parseIso(text));
    }

    @Test
    void validLeapDayAndWholeSecondRoundTrip() {
        LocalDateTime leap = LocalDateTime.of(2028, 2, 29, 23, 59, 59, 999_999_999);
        assertEquals("2028-02-29T23:59:59", Formatter.formatIso(leap));
        assertEquals(leap.withNano(0), Formatter.parseIso(Formatter.formatIso(leap)));
        assertEquals(leap.withNano(0), Formatter.parseIso(" 2028-02-29T23:59:59 "));
    }

    @Test
    void durationsKeepTotalHoursAndTruncateSubseconds() {
        Duration longStay = Duration.ofHours(100).plusMinutes(2).plusSeconds(3);
        assertEquals("100:02:03", Formatter.formatDurationHms(longStay));
        assertEquals("100 jam 2 mnt 3 dtk", Formatter.formatDurationDescriptive(longStay));
        assertEquals("00:00:00", Formatter.formatDurationHms(Duration.ofNanos(999_999_999)));
        assertEquals("0 dtk", Formatter.formatDurationDescriptive(Duration.ofNanos(999_999_999)));
        assertEquals("00:00:00", Formatter.formatDurationHms(Duration.ofNanos(-1)));
        assertEquals("0 dtk", Formatter.formatDurationDescriptive(Duration.ofNanos(-1)));
    }
}


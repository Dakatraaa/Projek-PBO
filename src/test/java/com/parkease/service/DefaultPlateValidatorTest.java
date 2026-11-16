package com.parkease.service;

import com.parkease.model.ParkingException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Unit Test DefaultPlateValidator")
class DefaultPlateValidatorTest {

    private PlateValidator validator;

    @BeforeEach
    void setUp() {
        validator = new DefaultPlateValidator();
    }

    @Test
    @DisplayName("Normalisasi string dengan spasi berlebih dan huruf kecil")
    void testNormalizeWhitespaceAndUppercase() throws ParkingException {
        assertEquals("AD1234AB", validator.normalizeAndValidate("  ad 1234 ab  "));
        assertEquals("B777XYZ", validator.normalizeAndValidate(" b   777   xyz "));
        assertEquals("D1A", validator.normalizeAndValidate("d 1 a"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "B1234XYZ",
            "AD1234",
            "AB1CD",
            "DK9999ZZZ",
            "R1234A",
            "PT1234AB",
            "PY1234AB"
    })
    @DisplayName("Format plat yang sah harus diterima")
    void testValidPlates(String plate) throws ParkingException {
        assertEquals(plate, validator.normalizeAndValidate(plate));
    }

    @Test
    @DisplayName("Plat null harus melempar ParkingException 'Nomor polisi wajib diisi'")
    void testNullPlateThrowsException() {
        ParkingException ex = assertThrows(ParkingException.class, () -> validator.normalizeAndValidate(null));
        assertEquals("Nomor polisi wajib diisi", ex.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "   ", "\t", "\n"})
    @DisplayName("Plat kosong atau hanya whitespace harus melempar 'Nomor polisi wajib diisi'")
    void testEmptyOrBlankPlateThrowsException(String blank) {
        ParkingException ex = assertThrows(ParkingException.class, () -> validator.normalizeAndValidate(blank));
        assertEquals("Nomor polisi wajib diisi", ex.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "AD-1234",       // Tanda minus tidak diizinkan
            "1234AB",        // Tanpa kode wilayah depan
            "ABCD1234",      // 4 huruf depan (maksimal 2)
            "B12345XYZ",     // 5 digit angka (maksimal 4)
            "B1234ABCD",     // 4 huruf belakang (maksimal 3)
            "B 1234 @#$",    // Karakter khusus
            "PLAT NOMOR"     // Format kata acak
    })
    @DisplayName("Format tidak sesuai regex harus melempar 'Format nomor polisi tidak valid'")
    void testInvalidPlateFormatThrowsException(String invalidPlate) {
        ParkingException ex = assertThrows(ParkingException.class, () -> validator.normalizeAndValidate(invalidPlate));
        assertEquals("Format nomor polisi tidak valid", ex.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"O1234AB", "O 1234 AB", "OA1234AB", "X1234AB", "ZZ1234AB"})
    @DisplayName("Kode wilayah yang tidak terdaftar harus ditolak")
    void testUnknownRegionCodeThrowsException(String plate) {
        ParkingException ex = assertThrows(ParkingException.class,
                () -> validator.normalizeAndValidate(plate));
        assertEquals("Format nomor polisi tidak valid", ex.getMessage());
    }
}


package com.parkease.service;

import com.parkease.model.CarVehicle;
import com.parkease.model.MotorVehicle;
import com.parkease.model.TruckVehicle;
import com.parkease.model.Vehicle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Unit Test DefaultFeeCalculator")
class DefaultFeeCalculatorTest {

    private FeeCalculator calculator;
    private Vehicle motor;
    private Vehicle mobil;
    private Vehicle truk;

    @BeforeEach
    void setUp() {
        calculator = new DefaultFeeCalculator();
        motor = new MotorVehicle("B1111MOT");
        mobil = new CarVehicle("B2222CAR");
        truk = new TruckVehicle("B3333TRK");
    }

    @Test
    @DisplayName("Kasus contoh PRD: Mobil 2 jam 10 menit = Rp11.000")
    void testPrdExampleMobil2Jam10Menit() {
        // 2 jam 10 menit = 2 * 3600 + 10 * 60 = 7800 detik -> 3 jam tagihan
        Duration duration = Duration.ofHours(2).plusMinutes(10);
        long fee = calculator.calculate(mobil, duration);
        assertEquals(11_000L, fee);
    }

    @Test
    @DisplayName("Kasus contoh PRD: Motor 5 menit = Rp2.000")
    void testPrdExampleMotor5Menit() {
        Duration duration = Duration.ofMinutes(5);
        long fee = calculator.calculate(motor, duration);
        assertEquals(2_000L, fee);
    }

    @Test
    @DisplayName("Kasus contoh PRD: Truk 24 jam 1 detik = Rp128.000")
    void testPrdExampleTruk24Jam1Detik() {
        Duration duration = Duration.ofHours(24).plusSeconds(1);
        long fee = calculator.calculate(truk, duration);
        assertEquals(128_000L, fee);
    }

    @Test
    @DisplayName("Batas 1: Durasi 0 detik menghasilkan tarif 1 jam pertama")
    void testBoundaryZeroSeconds() {
        assertEquals(2_000L, calculator.calculate(motor, Duration.ZERO));
        assertEquals(5_000L, calculator.calculate(mobil, Duration.ZERO));
        assertEquals(8_000L, calculator.calculate(truk, Duration.ZERO));
    }

    @Test
    @DisplayName("Batas 2: Durasi 1 detik menghasilkan tarif 1 jam pertama")
    void testBoundaryOneSecond() {
        Duration duration = Duration.ofSeconds(1);
        assertEquals(2_000L, calculator.calculate(motor, duration));
        assertEquals(5_000L, calculator.calculate(mobil, duration));
        assertEquals(8_000L, calculator.calculate(truk, duration));
    }

    @Test
    @DisplayName("Batas 3: Durasi tepat 59 menit 59 detik (3599 detik) = 1 jam tagihan")
    void testBoundary59Minutes59Seconds() {
        Duration duration = Duration.ofSeconds(3599);
        assertEquals(2_000L, calculator.calculate(motor, duration));
        assertEquals(5_000L, calculator.calculate(mobil, duration));
        assertEquals(8_000L, calculator.calculate(truk, duration));
    }

    @Test
    @DisplayName("Batas 4: Durasi tepat 1 jam (3600 detik) = 1 jam tagihan")
    void testBoundaryExactOneHour() {
        Duration duration = Duration.ofHours(1);
        assertEquals(2_000L, calculator.calculate(motor, duration));
        assertEquals(5_000L, calculator.calculate(mobil, duration));
        assertEquals(8_000L, calculator.calculate(truk, duration));
    }

    @Test
    @DisplayName("Batas 5: Durasi 1 jam 1 detik (3601 detik) = 2 jam tagihan")
    void testBoundaryOneHourOneSecond() {
        Duration duration = Duration.ofHours(1).plusSeconds(1);
        // Motor: 2000 + 1 * 1000 = 3000
        assertEquals(3_000L, calculator.calculate(motor, duration));
        // Mobil: 5000 + 1 * 3000 = 8000
        assertEquals(8_000L, calculator.calculate(mobil, duration));
        // Truk: 8000 + 1 * 5000 = 13000
        assertEquals(13_000L, calculator.calculate(truk, duration));
    }

    @Test
    @DisplayName("Batas 6: Durasi tepat 24 jam (86400 detik) = 24 jam tagihan")
    void testBoundaryExact24Hours() {
        Duration duration = Duration.ofHours(24);
        // Truk: 8000 + 23 * 5000 = 123.000
        assertEquals(123_000L, calculator.calculate(truk, duration));
        // Mobil: 5000 + 23 * 3000 = 74.000
        assertEquals(74_000L, calculator.calculate(mobil, duration));
        // Motor: 2000 + 23 * 1000 = 25.000
        assertEquals(25_000L, calculator.calculate(motor, duration));
    }

    @Test
    @DisplayName("Batas 7: Durasi negatif menghasilkan tarif 1 jam pertama")
    void testBoundaryNegativeDuration() {
        Duration duration = Duration.ofSeconds(-10);
        assertEquals(2_000L, calculator.calculate(motor, duration));
    }

    @Test
    @DisplayName("Batas 8: Durasi sangat panjang (multi-hari tanpa batas harian)")
    void testBoundaryMultiDayNoCap() {
        // 48 jam persis: 48 jam tagihan. Truk: 8000 + 47 * 5000 = 243.000
        Duration duration = Duration.ofHours(48);
        assertEquals(243_000L, calculator.calculate(truk, duration));
    }

    @Test
    @DisplayName("Validasi argumen null melempar NullPointerException")
    void testNullArgumentsValidation() {
        assertThrows(NullPointerException.class, () -> calculator.calculate(null, Duration.ofHours(1)));
        assertThrows(NullPointerException.class, () -> calculator.calculate(motor, null));
    }

    @Test
    @DisplayName("Konfigurasi tarif dinamis owner bekerja dengan benar")
    void testCustomRatesConfiguration() {
        DefaultFeeCalculator dfc = (DefaultFeeCalculator) calculator;
        // Ubah tarif mobil: jam ke-1 = 6000, jam berikutnya = 4000
        dfc.setRate(com.parkease.model.VehicleType.MOBIL, 6_000L, 4_000L);
        assertEquals(6_000L, dfc.getFirstHourRate(com.parkease.model.VehicleType.MOBIL));
        assertEquals(4_000L, dfc.getHourlyRate(com.parkease.model.VehicleType.MOBIL));

        // 2 jam 10 menit -> 3 jam tagihan: 6000 + 2 * 4000 = 14000
        Duration duration = Duration.ofHours(2).plusMinutes(10);
        assertEquals(14_000L, dfc.calculate(mobil, duration));

        // Reset ke default
        dfc.resetToDefaults();
        assertEquals(5_000L, dfc.getFirstHourRate(com.parkease.model.VehicleType.MOBIL));
        assertEquals(3_000L, dfc.getHourlyRate(com.parkease.model.VehicleType.MOBIL));
        assertEquals(11_000L, dfc.calculate(mobil, duration));
    }

    @Test
    @DisplayName("Validasi tarif negatif melempar IllegalArgumentException")
    void testNegativeRateThrowsException() {
        DefaultFeeCalculator dfc = (DefaultFeeCalculator) calculator;
        assertThrows(IllegalArgumentException.class,
                () -> dfc.setRate(com.parkease.model.VehicleType.MOTOR, -1000L, 1000L));
        assertThrows(IllegalArgumentException.class,
                () -> dfc.setRate(com.parkease.model.VehicleType.MOTOR, 2000L, -500L));
    }
}


package com.parkease.service;

import com.parkease.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Unit Test StatisticsService")
class StatisticsServiceTest {

    private SlotAllocator allocator;
    private List<Transaction> transactionList;
    private StatisticsService statisticsService;

    @BeforeEach
    void setUp() {
        allocator = new DefaultSlotAllocator();
        transactionList = new ArrayList<>();
        statisticsService = new StatisticsService(allocator, () -> transactionList);
    }

    @Test
    @DisplayName("Metrik slot didelegasikan dengan benar ke SlotAllocator")
    void testSlotMetricsDelegation() throws ParkingException {
        assertEquals(30, statisticsService.totalSlots());
        assertEquals(30, statisticsService.freeSlots());
        assertEquals(0, statisticsService.usedSlots());

        allocator.allocate(new MotorVehicle("B1111MOT"));
        allocator.allocate(new CarVehicle("B2222CAR"));

        assertEquals(30, statisticsService.totalSlots());
        assertEquals(28, statisticsService.freeSlots());
        assertEquals(2, statisticsService.usedSlots());
    }

    @Test
    @DisplayName("Statistik ketika belum ada data transaksi")
    void testEmptyTransactions() {
        assertEquals(0L, statisticsService.totalRevenue());
        assertEquals(0L, statisticsService.averageDurationMinutes());
        assertEquals(0, statisticsService.completedCount());

        Map<VehicleType, Integer> count = statisticsService.countByType();
        assertEquals(0, count.get(VehicleType.MOTOR));
        assertEquals(0, count.get(VehicleType.MOBIL));
        assertEquals(0, count.get(VehicleType.TRUK));
    }

    @Test
    @DisplayName("totalRevenue dan averageDurationMinutes hanya menghitung transaksi berstatus DONE")
    void testRevenueAndAverageOnlyDone() {
        LocalDateTime baseTime = LocalDateTime.of(2026, 11, 10, 8, 0, 0);

        // Transaksi DONE 1: Mobil, durasi 120 menit (2 jam), biaya 8.000
        Transaction done1 = new Transaction("TRX-00001", "B1111CAR", VehicleType.MOBIL, "C-01",
                baseTime, baseTime.plusHours(2), 8_000L, TransactionStatus.DONE);

        // Transaksi DONE 2: Truk, durasi 60 menit (1 jam), biaya 8.000
        Transaction done2 = new Transaction("TRX-00002", "B2222TRK", VehicleType.TRUK, "T-01",
                baseTime, baseTime.plusHours(1), 8_000L, TransactionStatus.DONE);

        // Transaksi ACTIVE: Motor, masih parkir, fee 0
        Transaction active = Transaction.createActive("TRX-00003", "B3333MOT", VehicleType.MOTOR, "M-01",
                baseTime);

        transactionList.addAll(List.of(done1, done2, active));

        // Total pendapatan: 8.000 + 8.000 = 16.000 (ACTIVE tidak dihitung)
        assertEquals(16_000L, statisticsService.totalRevenue());

        // Completed count: 2 (ACTIVE tidak dihitung)
        assertEquals(2, statisticsService.completedCount());

        // Rata-rata durasi: (120 + 60) / 2 = 90 menit (ACTIVE tidak dihitung)
        assertEquals(90L, statisticsService.averageDurationMinutes());

        // countByType menghitung seluruh transaksi (ACTIVE dan DONE)
        Map<VehicleType, Integer> counts = statisticsService.countByType();
        assertEquals(1, counts.get(VehicleType.MOTOR)); // 1 ACTIVE
        assertEquals(1, counts.get(VehicleType.MOBIL)); // 1 DONE
        assertEquals(1, counts.get(VehicleType.TRUK));  // 1 DONE
    }

    @Test
    @DisplayName("Statistik diperbarui secara dinamis dari Supplier tanpa caching lokal")
    void testDynamicSupplierEvaluation() {
        assertEquals(0L, statisticsService.totalRevenue());

        LocalDateTime now = LocalDateTime.of(2026, 11, 10, 10, 0);
        Transaction done = new Transaction("TRX-00001", "AD1234AB", VehicleType.MOBIL, "C-01",
                now.minusHours(1), now, 5_000L, TransactionStatus.DONE);
        transactionList.add(done);

        // Harus langsung terefleksi tanpa perlu reload manual
        assertEquals(5_000L, statisticsService.totalRevenue());
        assertEquals(1, statisticsService.completedCount());
    }

    @Test
    @DisplayName("Validasi argumen konstruktor null melempar NullPointerException")
    void testNullArgumentsValidation() {
        assertThrows(NullPointerException.class, () -> new StatisticsService(null, () -> transactionList));
        assertThrows(NullPointerException.class, () -> new StatisticsService(allocator, null));
    }

    @Test
    void averageRoundsOnlyAfterCombiningDurations() {
        LocalDateTime entry = LocalDateTime.of(2026, 11, 10, 8, 0);
        transactionList.add(Transaction.createActive("TRX-00001", "B1AA", VehicleType.MOBIL, "C-01", entry)
                .complete(entry.plusSeconds(59), 5000L));
        transactionList.add(Transaction.createActive("TRX-00002", "B2AA", VehicleType.MOTOR, "M-01", entry)
                .complete(entry.plusSeconds(61), 2000L));
        assertEquals(1L, statisticsService.averageDurationMinutes());
    }

    @Test
    void activeOnlyDoesNotContributeToCompletedMetrics() {
        transactionList.add(Transaction.createActive("TRX-00001", "B1AA", VehicleType.MOBIL, "C-01",
                LocalDateTime.of(2026, 11, 10, 8, 0)));
        assertEquals(0L, statisticsService.totalRevenue());
        assertEquals(0L, statisticsService.averageDurationMinutes());
        assertEquals(0, statisticsService.completedCount());
        assertEquals(1, statisticsService.countByType().get(VehicleType.MOBIL));
    }

    @Test
    void revenueUsesLongAndDurationsCanExceedOneDay() {
        LocalDateTime entry = LocalDateTime.of(2026, 11, 10, 8, 0);
        transactionList.add(Transaction.createActive("TRX-00001", "B1AA", VehicleType.TRUK, "T-01", entry)
                .complete(entry.plusHours(49).plusSeconds(59), 3_000_000_000L));
        transactionList.add(Transaction.createActive("TRX-00002", "B2AA", VehicleType.MOBIL, "C-01", entry)
                .complete(entry.plusHours(1).plusSeconds(59), 2_000_000_000L));
        assertEquals(5_000_000_000L, statisticsService.totalRevenue());
        assertEquals(1500L, statisticsService.averageDurationMinutes());
    }

    @Test
    void countByTypeIsIndependentUnmodifiableSnapshot() {
        Map<VehicleType, Integer> before = statisticsService.countByType();
        transactionList.add(Transaction.createActive("TRX-00001", "B1AA", VehicleType.MOTOR, "M-01",
                LocalDateTime.of(2026, 11, 10, 8, 0)));
        Map<VehicleType, Integer> after = statisticsService.countByType();
        assertEquals(Map.of(VehicleType.MOTOR, 0, VehicleType.MOBIL, 0, VehicleType.TRUK, 0), before);
        assertEquals(1, after.get(VehicleType.MOTOR));
        assertThrows(UnsupportedOperationException.class, () -> after.put(VehicleType.MOTOR, 9));
        transactionList.clear();
        assertEquals(1, after.get(VehicleType.MOTOR));
    }

    @Test
    void everyMetricFetchesSupplierAgainIncludingReplacementOfSourceList() {
        AtomicInteger calls = new AtomicInteger();
        statisticsService = new StatisticsService(allocator, () -> {
            calls.incrementAndGet();
            return transactionList;
        });
        statisticsService.totalRevenue();
        statisticsService.averageDurationMinutes();
        statisticsService.completedCount();
        statisticsService.countByType();
        assertEquals(4, calls.get());

        LocalDateTime entry = LocalDateTime.of(2026, 11, 10, 8, 0);
        transactionList = List.of(Transaction.createActive("TRX-00001", "B1AA", VehicleType.MOTOR, "M-01", entry)
                .complete(entry.plusMinutes(5), 2000L));
        assertEquals(2000L, statisticsService.totalRevenue());
        assertEquals(5L, statisticsService.averageDurationMinutes());
        assertEquals(1, statisticsService.completedCount());
        assertEquals(1, statisticsService.countByType().get(VehicleType.MOTOR));
        assertEquals(8, calls.get());
    }

    @Test
    void zeroDurationCompletedTransactionIsStillCounted() {
        LocalDateTime entry = LocalDateTime.of(2026, 11, 10, 8, 0);
        transactionList.add(Transaction.createActive("TRX-00001", "B1AA", VehicleType.MOTOR, "M-01", entry)
                .complete(entry, 2000L));
        assertEquals(0L, statisticsService.averageDurationMinutes());
        assertEquals(1, statisticsService.completedCount());
        assertEquals(2000L, statisticsService.totalRevenue());
    }
}


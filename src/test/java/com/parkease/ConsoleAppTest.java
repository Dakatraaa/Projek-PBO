package com.parkease;

import com.parkease.model.Transaction;
import com.parkease.model.TransactionStatus;
import com.parkease.service.DefaultFeeCalculator;
import com.parkease.service.DefaultPlateValidator;
import com.parkease.service.DefaultSlotAllocator;
import com.parkease.service.ParkingService;
import com.parkease.service.StatisticsService;
import com.parkease.storage.DataStore;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Tes alur menu konsol dengan penyimpanan memori agar tidak menulis CSV. */
class ConsoleAppTest {
    private final MemoryStore store = new MemoryStore();
    private final DefaultSlotAllocator slots = new DefaultSlotAllocator();
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-10T01:00:00Z"),
            ZoneId.of("Asia/Jakarta"));
    private final ParkingService parking = new ParkingService(slots, new DefaultFeeCalculator(),
            new DefaultPlateValidator(), store, clock);
    private final StatisticsService statistics = new StatisticsService(slots, parking::getHistory);

    @Test
    void menuRunsEntryExitSlotsHistoryAndStatistics() throws Exception {
        parking.init();
        String output = run("1\n ad 1234 ab \n2\nC-01\n3\n2\nAD1234AB\ny\n4\n5\n0\n");

        assertTrue(output.contains("Masuk berhasil: TRX-00001 | AD1234AB | Mobil | C-01"));
        assertTrue(output.contains("C-01 | Mobil | AD1234AB"));
        assertTrue(output.contains("Pratinjau: AD1234AB | C-01 | Rp5.000"));
        assertTrue(output.contains("Keluar berhasil: TRX-00001 | Rp5.000"));
        assertTrue(output.contains("TRX-00001 | AD1234AB | Mobil | C-01 | DONE | Rp5.000"));
        assertTrue(output.contains("Slot: total 30 | terisi 0 | kosong 30"));
        assertTrue(output.contains("Selesai: 1 | pendapatan Rp5.000 | rata-rata durasi 0 menit"));
        assertEquals(TransactionStatus.DONE, parking.getHistory().get(0).getStatus());
        assertEquals(parking.getHistory(), store.saved);
        assertEquals(2, store.saves);
    }

    @Test
    void declinedCheckoutKeepsTransactionActive() throws Exception {
        parking.init();
        String output = run("1\nB777XYZ\n1\nM-01\n2\nB777XYZ\nn\n0\n");

        assertTrue(output.contains("Keluar dibatalkan"));
        assertEquals(1, parking.getActiveTransactions().size());
        assertEquals(1, slots.used());
        assertEquals(1, store.saves);
    }

    @Test
    void invalidChoiceAndEndOfInputDoNotMutateState() throws Exception {
        parking.init();
        String output = run("9\n1\nB777XYZ\n9\n");

        assertTrue(output.contains("Menu tidak dikenal"));
        assertTrue(output.contains("Jenis kendaraan tidak dikenal"));
        assertTrue(output.endsWith("Sampai jumpa." + System.lineSeparator()));
        assertTrue(parking.getHistory().isEmpty());
        assertEquals(0, store.saves);
    }

    private String run(String script) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ConsoleApp app = new ConsoleApp(parking, statistics,
                new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)),
                new PrintStream(bytes, true, StandardCharsets.UTF_8));
        app.run();
        return bytes.toString(StandardCharsets.UTF_8);
    }

    private static final class MemoryStore implements DataStore {
        private List<Transaction> saved = List.of();
        private int saves;

        @Override
        public void save(List<Transaction> all) throws IOException {
            saved = List.copyOf(all);
            saves++;
        }

        @Override
        public List<Transaction> load() throws IOException {
            return saved;
        }
    }
}

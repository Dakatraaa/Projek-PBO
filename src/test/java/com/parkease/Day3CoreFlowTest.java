package com.parkease;

import com.parkease.model.Transaction;
import com.parkease.model.TransactionStatus;
import com.parkease.model.VehicleType;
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
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Skenario penerimaan alur CLI A1 dengan aturan produksi A2 dan penyimpanan memori. */
class Day3CoreFlowTest {

    @Test
    void selectedSlotIsPersistedAndInvalidSelectionDoesNotSave() throws Exception {
        MemoryStore store = new MemoryStore();
        MutableClock clock = new MutableClock();
        DefaultSlotAllocator slots = new DefaultSlotAllocator();
        ParkingService parking = createService(slots, store, clock);
        parking.init();

        Transaction chosen = parking.checkIn("AD1234AB", VehicleType.MOTOR, "M-04");
        assertEquals("M-04", chosen.getSlotCode());
        assertFalse(slots.getAllSlots().get(0).isOccupied());
        assertEquals(1, store.saves);
        assertThrows(com.parkease.model.ParkingException.class,
                () -> parking.checkIn("AD2222AB", VehicleType.MOTOR, "M-04"));
        assertThrows(com.parkease.model.ParkingException.class,
                () -> parking.checkIn("AD3333AB", VehicleType.MOTOR, "C-01"));
        assertEquals(1, store.saves);
        assertEquals(1, parking.getHistory().size());
    }

    @Test
    void cliCheckoutAndRestartPreserveActiveSlotsHistoryAndNextId() throws Exception {
        MemoryStore store = new MemoryStore();
        MutableClock clock = new MutableClock();
        DefaultSlotAllocator slots = new DefaultSlotAllocator();
        ParkingService parking = createService(slots, store, clock);
        parking.init();
        StatisticsService statistics = new StatisticsService(slots, parking::getHistory);

        String entry = run(parking, statistics,
                "1\n AD 1234 AB \n1\nM-01\n1\nB 777 XYZ\n2\nC-01\n1\nad1234ab\n1\nM-02\n3\n0\n");
        assertTrue(entry.contains("Masuk berhasil: TRX-00001 | AD1234AB | Motor | M-01"));
        assertTrue(entry.contains("Masuk berhasil: TRX-00002 | B777XYZ | Mobil | C-01"));
        assertTrue(entry.contains("Gagal: Kendaraan dengan nomor polisi AD1234AB masih parkir"));
        assertTrue(entry.contains("M-01 | Motor | AD1234AB"));
        assertTrue(entry.contains("C-01 | Mobil | B777XYZ"));
        assertEquals(2, store.saves);

        clock.advance(Duration.ofMinutes(130));
        String exit = run(parking, statistics, "2\nB777XYZ\ny\n4\n5\n0\n");
        assertTrue(exit.contains("Pratinjau: B777XYZ | C-01 | Rp11.000"));
        assertTrue(exit.contains("Keluar berhasil: TRX-00002 | Rp11.000"));
        assertTrue(exit.contains("TRX-00002 | B777XYZ | Mobil | C-01 | DONE | Rp11.000"));
        assertTrue(exit.contains("Slot: total 30 | terisi 1 | kosong 29"));
        assertTrue(exit.contains("Selesai: 1 | pendapatan Rp11.000 | rata-rata durasi 130 menit"));
        assertEquals(TransactionStatus.ACTIVE, parking.findActive("AD1234AB").orElseThrow().getStatus());
        assertEquals(3, store.saves);

        DefaultSlotAllocator restoredSlots = new DefaultSlotAllocator();
        ParkingService restored = createService(restoredSlots, store, clock);
        restored.init();
        assertEquals("AD1234AB", restoredSlots.getAllSlots().get(0).getPlate());
        assertFalse(restoredSlots.getAllSlots().get(10).isOccupied());
        String afterRestart = run(restored,
                new StatisticsService(restoredSlots, restored::getHistory),
                "1\nB888XYZ\n2\nC-01\n0\n");
        assertTrue(afterRestart.contains("Masuk berhasil: TRX-00003 | B888XYZ | Mobil | C-01"));
        assertEquals(3, restored.getHistory().size());
        assertEquals(4, store.saves);
    }

    @Test
    void eleventhMotorIsRejectedWithoutSavingOrConsumingAnId() throws Exception {
        MemoryStore store = new MemoryStore();
        MutableClock clock = new MutableClock();
        DefaultSlotAllocator slots = new DefaultSlotAllocator();
        ParkingService parking = createService(slots, store, clock);
        parking.init();

        StringBuilder script = new StringBuilder();
        for (int number = 1; number <= 11; number++) {
            script.append("1\nAD").append(number).append("AA\n1\n");
            if (number <= 10) {
                script.append(String.format("M-%02d%n", number));
            }
        }
        script.append("5\n0\n");
        String output = run(parking, new StatisticsService(slots, parking::getHistory), script.toString());

        assertTrue(output.contains("Gagal: Slot untuk Motor sudah penuh"));
        assertTrue(output.contains("Slot: total 30 | terisi 10 | kosong 20"));
        assertEquals(10, parking.getActiveTransactions().size());
        assertEquals(10, store.saves);
        assertEquals("TRX-00010", parking.getHistory().get(9).getId());
        assertEquals(VehicleType.MOTOR, parking.getHistory().get(9).getType());
    }

    private static ParkingService createService(DefaultSlotAllocator slots, DataStore store, Clock clock) {
        return new ParkingService(slots, new DefaultFeeCalculator(),
                new DefaultPlateValidator(), store, clock);
    }

    private static String run(ParkingService parking, StatisticsService statistics, String script) {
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
        public List<Transaction> load() throws IOException {
            return List.copyOf(saved);
        }

        @Override
        public void save(List<Transaction> all) throws IOException {
            saved = List.copyOf(all);
            saves++;
        }
    }

    private static final class MutableClock extends Clock {
        private Instant instant = Instant.parse("2026-11-10T01:00:00Z");
        private final ZoneId zone = ZoneId.of("Asia/Jakarta");

        @Override
        public ZoneId getZone() { return zone; }

        @Override
        public Clock withZone(ZoneId newZone) { return Clock.fixed(instant, newZone); }

        @Override
        public Instant instant() { return instant; }

        void advance(Duration duration) { instant = instant.plus(duration); }
    }
}

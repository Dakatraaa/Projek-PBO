package com.parkease.ui;

import com.parkease.model.Transaction;
import com.parkease.model.VehicleType;
import com.parkease.service.DefaultFeeCalculator;
import com.parkease.service.DefaultPlateValidator;
import com.parkease.service.DefaultSlotAllocator;
import com.parkease.service.ParkingService;
import com.parkease.service.StatisticsService;
import com.parkease.storage.DataStore;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Tes ringkasan awal dan pembaruan dashboard setelah transaksi dari thread kerja. */
class DashboardPanelTest {
    private final MemoryStore store = new MemoryStore();
    private final DefaultSlotAllocator slots = new DefaultSlotAllocator();
    private final MutableClock clock = new MutableClock();
    private final ParkingService parking = new ParkingService(slots, new DefaultFeeCalculator(),
            new DefaultPlateValidator(), store, clock);
    private final StatisticsService statistics = new StatisticsService(slots, parking::getHistory);

    @Test
    void emptyDashboardShowsThirtyFreeSlotsAndZeroStatistics() throws Exception {
        parking.init();
        DashboardPanel panel = createOnEdt();

        assertValue(panel, "dashboard.total", "30");
        assertValue(panel, "dashboard.free", "30");
        assertValue(panel, "dashboard.used", "0");
        assertValue(panel, "dashboard.revenue", "Rp0");
        assertValue(panel, "dashboard.completed", "0");
        assertValue(panel, "dashboard.average", "0 menit");
        assertValue(panel, "dashboard.type.motor", "0");
        assertValue(panel, "dashboard.type.mobil", "0");
        assertValue(panel, "dashboard.type.truk", "0");
    }

    @Test
    void listenerUpdatesDashboardAfterBackgroundCheckInAndCheckOut() throws Exception {
        parking.init();
        DashboardPanel panel = createOnEdt();
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            worker.submit(() -> parking.checkIn("AD 1234 AB", VehicleType.MOBIL))
                    .get(3, TimeUnit.SECONDS);
            flushEdt();
            assertValue(panel, "dashboard.free", "29");
            assertValue(panel, "dashboard.used", "1");
            assertValue(panel, "dashboard.revenue", "Rp0");
            assertValue(panel, "dashboard.type.mobil", "1");

            clock.advance(Duration.ofMinutes(130));
            long previewFee = parking.previewCheckOut("AD1234AB").getFee();
            assertEquals(11000L, previewFee);
            worker.submit(() -> parking.checkOut("AD1234AB", previewFee))
                    .get(3, TimeUnit.SECONDS);
            flushEdt();
            assertValue(panel, "dashboard.free", "30");
            assertValue(panel, "dashboard.used", "0");
            assertValue(panel, "dashboard.revenue", "Rp11.000");
            assertValue(panel, "dashboard.completed", "1");
            assertValue(panel, "dashboard.average", "130 menit");
            assertValue(panel, "dashboard.type.mobil", "1");
            assertEquals(parking.getHistory(), store.saved);
        } finally {
            worker.shutdownNow();
        }
    }

    private DashboardPanel createOnEdt() throws Exception {
        AtomicReference<DashboardPanel> panel = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> panel.set(new DashboardPanel(parking, statistics)));
        return panel.get();
    }

    private void assertValue(DashboardPanel panel, String name, String expected) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JLabel label = findLabel(panel, name);
            assertNotNull(label, "Label tidak ditemukan: " + name);
            assertEquals(expected, label.getText());
        });
    }

    private static JLabel findLabel(Container parent, String name) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JLabel label && name.equals(label.getName())) {
                return label;
            }
            if (child instanceof Container container) {
                JLabel found = findLabel(container, name);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void flushEdt() throws Exception {
        SwingUtilities.invokeAndWait(() -> {});
    }

    private static final class MemoryStore implements DataStore {
        private List<Transaction> saved = List.of();

        @Override
        public void save(List<Transaction> all) throws IOException {
            saved = List.copyOf(all);
        }

        @Override
        public List<Transaction> load() throws IOException {
            return saved;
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

package com.parkease.ui;

import com.parkease.model.Transaction;
import com.parkease.model.VehicleType;
import com.parkease.service.DefaultFeeCalculator;
import com.parkease.service.DefaultPlateValidator;
import com.parkease.service.DefaultSlotAllocator;
import com.parkease.service.HistoryService;
import com.parkease.service.ParkingService;
import com.parkease.service.StatisticsService;
import com.parkease.storage.DataStore;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

/** Memeriksa pemasangan panel A1/A2 dan navigasi pada EDT. */
class MainFrameIntegrationTest {

    @Test
    void fullFrameMountsA3PagesAndStopsLiveUpdaterOnNavigation() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        DefaultSlotAllocator slots = new DefaultSlotAllocator();
        Clock clock = Clock.fixed(Instant.parse("2026-11-10T01:00:00Z"),
                ZoneId.of("Asia/Jakarta"));
        ParkingService parking = new ParkingService(slots, new DefaultFeeCalculator(),
                new DefaultPlateValidator(), new EmptyStore(), clock);
        parking.init();
        StatisticsService statistics = new StatisticsService(slots, parking::getHistory);
        HistoryService history = new HistoryService(parking::getHistory);

        SwingUtilities.invokeAndWait(() -> {
            MainFrame frame = new MainFrame(parking, statistics, history, clock);
            try {
                assertInstanceOf(HistoryPanel.class, findPage(frame, "Riwayat"));
                ActiveVehiclesPanel active = assertInstanceOf(ActiveVehiclesPanel.class,
                        findPage(frame, "Kendaraan Aktif"));
                assertFalse(active.isActive());
                frame.showPage("Kendaraan Aktif");
                assertTrue(active.isActive());
                frame.showPage("Riwayat");
                assertFalse(active.isActive());
                frame.showPage("Kendaraan Aktif");
                frame.dispose();
                assertFalse(active.isActive());
            } finally {
                frame.dispose();
            }
        });
    }

    @Test
    void activePageLifecycleFollowsNavigationAndWindowDisposal() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        SwingUtilities.invokeAndWait(() -> {
            MainFrame frame = new MainFrame();
            AtomicInteger starts = new AtomicInteger();
            AtomicInteger stops = new AtomicInteger();
            try {
                frame.setActiveVehiclesPage(new JPanel(), starts::incrementAndGet,
                        stops::incrementAndGet);
                frame.showPage("Kendaraan Aktif");
                frame.showPage("Kendaraan Aktif");
                assertEquals(1, starts.get());
                assertEquals(0, stops.get());

                frame.showPage("Dashboard");
                assertEquals(1, stops.get());
                frame.showPage("Kendaraan Aktif");
                assertEquals(2, starts.get());
                frame.dispose();
                assertEquals(2, stops.get());
            } finally {
                frame.dispose();
            }
        });
    }

    @Test
    void corePanelsReplacePlaceholdersAndNavigationShowsSelectedPage() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        DefaultSlotAllocator slots = new DefaultSlotAllocator();
        ParkingService parking = new ParkingService(slots, new DefaultFeeCalculator(),
                new DefaultPlateValidator(), new EmptyStore(), Clock.systemDefaultZone());
        parking.init();
        StatisticsService statistics = new StatisticsService(slots, parking::getHistory);

        SwingUtilities.invokeAndWait(() -> {
            MainFrame frame = new MainFrame(parking, statistics);
            try {
                assertInstanceOf(DashboardPanel.class, findPage(frame, "Dashboard"));
                assertInstanceOf(EntryPanel.class, findPage(frame, "Kendaraan Masuk"));
                assertInstanceOf(SlotGridPanel.class, findPage(frame, "Slot Parkir"));
                assertInstanceOf(ExitPanel.class, findPage(frame, "Kendaraan Keluar"));
                assertNotNull(findPage(frame, "Kendaraan Aktif"));
                assertNotNull(findPage(frame, "Riwayat"));

                frame.showPage("Slot Parkir");
                assertTrue(findPage(frame, "Slot Parkir").isVisible());
                assertFalse(findPage(frame, "Dashboard").isVisible());
                assertEquals(UITheme.COLOR_CARD_BG, findNavigationButton(frame, "Slot Parkir").getBackground());
                assertEquals(UITheme.COLOR_NAVY, findNavigationButton(frame, "Slot Parkir").getForeground());
                assertEquals(UITheme.COLOR_NAVY, findNavigationButton(frame, "Dashboard").getBackground());
                assertEquals(Color.WHITE, findNavigationButton(frame, "Dashboard").getForeground());
                frame.showPage("Dashboard");
                assertTrue(findPage(frame, "Dashboard").isVisible());
                assertEquals(UITheme.COLOR_CARD_BG, findNavigationButton(frame, "Dashboard").getBackground());
            } finally {
                frame.dispose();
            }
        });
    }

    @Test
    void backgroundTransactionsRefreshDashboardAndSlotGridTogether() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        DefaultSlotAllocator slots = new DefaultSlotAllocator();
        MemoryStore store = new MemoryStore();
        Clock clock = Clock.fixed(Instant.parse("2026-11-10T01:00:00Z"),
                ZoneId.of("Asia/Jakarta"));
        ParkingService parking = new ParkingService(slots, new DefaultFeeCalculator(),
                new DefaultPlateValidator(), store, clock);
        parking.init();
        StatisticsService statistics = new StatisticsService(slots, parking::getHistory);
        AtomicReference<MainFrame> frameRef = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> frameRef.set(new MainFrame(parking, statistics)));
        MainFrame frame = frameRef.get();
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            worker.submit(() -> parking.checkIn("AD 1234 AB", VehicleType.MOTOR))
                    .get(3, TimeUnit.SECONDS);
            SwingUtilities.invokeAndWait(() -> {
                assertEquals("1", findLabel(frame, "dashboard.used").getText());
                assertTrue(findSlotButton(frame, "M-01").getToolTipText().contains("AD1234AB"));
            });

            worker.submit(() -> parking.checkOut("AD1234AB", 2000L))
                    .get(3, TimeUnit.SECONDS);
            SwingUtilities.invokeAndWait(() -> {
                assertEquals("0", findLabel(frame, "dashboard.used").getText());
                assertEquals("Rp2.000", findLabel(frame, "dashboard.revenue").getText());
                assertTrue(findSlotButton(frame, "M-01").getToolTipText().contains("Kosong"));
            });
            assertEquals(parking.getHistory(), store.saved);
        } finally {
            worker.shutdownNow();
            SwingUtilities.invokeAndWait(frame::dispose);
        }
    }

    private static JPanel findPage(MainFrame frame, String name) {
        return findPage(frame.getContentPane(), name);
    }

    private static JPanel findPage(Container parent, String name) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JPanel panel && name.equals(panel.getName())) {
                return panel;
            }
            if (child instanceof Container container) {
                JPanel found = findPage(container, name);
                if (found != null) return found;
            }
        }
        return null;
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

    private static JToggleButton findNavigationButton(Container parent, String text) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JToggleButton button && text.equals(button.getText())) {
                return button;
            }
            if (child instanceof Container container) {
                JToggleButton found = findNavigationButton(container, text);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static JButton findSlotButton(Container parent, String code) {
        for (Component child : parent.getComponents()) {
            if (child instanceof JButton button && button.getToolTipText() != null
                    && button.getToolTipText().startsWith("Slot: " + code + " |")) {
                return button;
            }
            if (child instanceof Container container) {
                JButton found = findSlotButton(container, code);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static final class EmptyStore implements DataStore {
        @Override
        public void save(List<Transaction> all) throws IOException {
            throw new UnsupportedOperationException("Tes ini tidak menyimpan transaksi");
        }

        @Override
        public List<Transaction> load() throws IOException {
            return List.of();
        }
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
}

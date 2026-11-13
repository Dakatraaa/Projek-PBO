package com.parkease.ui;

import com.parkease.model.Transaction;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

/** Memeriksa pemasangan panel A1/A2 dan navigasi pada EDT. */
class MainFrameIntegrationTest {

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
                frame.showPage("Dashboard");
                assertTrue(findPage(frame, "Dashboard").isVisible());
            } finally {
                frame.dispose();
            }
        });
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
}

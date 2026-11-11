package com.parkease.ui;

import com.parkease.model.Transaction;
import com.parkease.model.VehicleType;
import com.parkease.service.*;
import com.parkease.storage.DataStore;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

/**
 * Peluncur demo interaktif khusus untuk menguji dan melihat langsung
 * seluruh komponen visual milik Anggota A2 (EntryPanel, SlotGridPanel, ExitPanel).
 */
public class A2PreviewLauncher {

    public static void main(String[] args) {
        // Terapkan System Look and Feel
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }

        // Siapkan service dengan penyimpanan in-memory dummy
        SlotAllocator allocator = new DefaultSlotAllocator();
        FeeCalculator feeCalculator = new DefaultFeeCalculator();
        PlateValidator validator = new DefaultPlateValidator();

        DataStore memoryStore = new DataStore() {
            private final List<Transaction> list = new ArrayList<>();
            @Override
            public void save(List<Transaction> all) throws IOException {
                list.clear();
                list.addAll(all);
            }
            @Override
            public List<Transaction> load() throws IOException {
                return new ArrayList<>(list);
            }
        };

        Clock clock = Clock.systemDefaultZone();
        ParkingService parkingService = new ParkingService(allocator, feeCalculator, validator, memoryStore, clock);

        try {
            parkingService.init();
            // Isi 2 sampel kendaraan awal agar slot langsung terlihat ada isinya
            parkingService.checkIn("AD1234AB", VehicleType.MOTOR);
            parkingService.checkIn("B777XYZ", VehicleType.MOBIL);
        } catch (Exception e) {
            e.printStackTrace();
        }

        // Buka Window Demo di Event Dispatch Thread (EDT)
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("ParkEase - Preview Khusus Modul Anggota A2");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setSize(1000, 700);
            frame.setLocationRelativeTo(null);

            // Container Tab untuk 3 Panel Milik A2
            JTabbedPane tabbedPane = new JTabbedPane();
            tabbedPane.setFont(UITheme.FONT_BOLD);

            EntryPanel entryPanel = new EntryPanel(parkingService);
            SlotGridPanel slotGridPanel = new SlotGridPanel(parkingService);
            ExitPanel exitPanel = new ExitPanel(parkingService);

            tabbedPane.addTab("1. Kendaraan Masuk (EntryPanel)", entryPanel);
            tabbedPane.addTab("2. Visualisasi 30 Slot (SlotGridPanel)", slotGridPanel);
            tabbedPane.addTab("3. Kendaraan Keluar (ExitPanel)", exitPanel);

            frame.add(tabbedPane);
            frame.setVisible(true);
        });
    }
}


package com.parkease;

import com.parkease.service.DefaultFeeCalculator;
import com.parkease.service.DefaultPlateValidator;
import com.parkease.service.DefaultSlotAllocator;
import com.parkease.service.HistoryService;
import com.parkease.service.ParkingService;
import com.parkease.service.StatisticsService;
import com.parkease.storage.AppLock;
import com.parkease.storage.FileDataStore;
import com.parkease.ui.MainFrame;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Arrays;

/** Titik masuk aplikasi: menyiapkan layanan dan memilih GUI atau konsol. */
public final class Main {
    private static final System.Logger LOGGER = System.getLogger(Main.class.getName());

    private Main() {
    }

    /** Menjalankan ParkEase; argumen {@code --console} memilih antarmuka teks. */
    public static void main(String[] args) {
        boolean console = Arrays.asList(args).contains("--console");
        Clock clock = Clock.systemDefaultZone();
        Path dataDir = Path.of("data");
        AppLock lock = new AppLock(dataDir.resolve("parkease.lock"));
        try {
            if (!lock.tryAcquire()) {
                showError("ParkEase sudah berjalan pada lokasi data ini.", console);
                return;
            }

            DefaultSlotAllocator slots = new DefaultSlotAllocator();
            ParkingService parking = new ParkingService(slots, new DefaultFeeCalculator(),
                    new DefaultPlateValidator(), new FileDataStore(dataDir.resolve("transactions.csv")), clock);
            parking.init();
            StatisticsService statistics = new StatisticsService(slots, parking::getHistory);

            if (console) {
                new ConsoleApp(parking, statistics, System.in, System.out).run();
                return;
            }
            if (GraphicsEnvironment.isHeadless()) {
                showError("Antarmuka grafis tidak tersedia. Gunakan --console.", true);
                return;
            }

            HistoryService history = new HistoryService(parking::getHistory);
            AppLock heldLock = lock;
            SwingUtilities.invokeLater(() -> openWindow(parking, statistics, history, clock, heldLock));
            lock = null; // kepemilikan lock berpindah ke jendela
        } catch (IOException | RuntimeException error) {
            LOGGER.log(System.Logger.Level.ERROR, "Gagal memulai ParkEase", error);
            showError(error.getMessage(), console);
        } finally {
            closeLock(lock);
        }
    }

    private static void openWindow(ParkingService parking, StatisticsService statistics,
                                   HistoryService history, Clock clock, AppLock lock) {
        try {
            MainFrame frame = new MainFrame(parking, statistics, history, clock);
            frame.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosed(WindowEvent event) {
                    closeLock(lock);
                }
            });
            frame.setVisible(true);
        } catch (RuntimeException error) {
            closeLock(lock);
            LOGGER.log(System.Logger.Level.ERROR, "Gagal membuka jendela ParkEase", error);
            showError(error.getMessage(), false);
        }
    }

    private static void showError(String message, boolean console) {
        String text = message == null ? "Terjadi kesalahan saat memulai ParkEase." : message;
        if (console || GraphicsEnvironment.isHeadless()) {
            System.err.println(text);
        } else {
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null, text,
                    "ParkEase", JOptionPane.ERROR_MESSAGE));
        }
    }

    private static void closeLock(AppLock lock) {
        if (lock != null) {
            try {
                lock.close();
            } catch (IOException error) {
                LOGGER.log(System.Logger.Level.WARNING, "Gagal melepas lock ParkEase", error);
            }
        }
    }
}

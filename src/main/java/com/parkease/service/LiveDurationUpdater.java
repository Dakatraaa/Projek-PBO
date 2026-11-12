package com.parkease.service;

import com.parkease.model.Transaction;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Pemicu berkala yang menghitung durasi parkir kendaraan aktif (PRD v2.0 bagian 8.2).
 *
 * <ul>
 *   <li>Satu thread daemon ({@link ScheduledExecutorService}); {@link #start()} dua kali tidak
 *       membuat thread kedua.</li>
 *   <li>Durasi dihitung dari {@link Clock}, bukan counter manual.</li>
 *   <li>Hasil tiap tick berupa {@code List<LiveEntry>} snapshot; tidak mengubah data maupun berkas.</li>
 *   <li>{@link RuntimeException} dari supplier/callback dicatat ke {@link #getLastError()} dan
 *       tick berikutnya tetap berjalan. {@link Error} (mis. OutOfMemoryError) sengaja TIDAK ditelan.</li>
 * </ul>
 *
 * <p><b>Threading:</b> {@code onTick} dipanggil pada thread updater, BUKAN EDT. Callback yang
 * menyentuh komponen Swing wajib memakai {@code SwingUtilities.invokeLater}.
 * Kelas ini tidak mengimpor Swing.
 */
public final class LiveDurationUpdater {

    private static final Logger LOG = Logger.getLogger(LiveDurationUpdater.class.getName());
    private static final String THREAD_NAME = "parkease-live-updater";

    private final Supplier<List<Transaction>> activeSupplier;
    private final Consumer<List<LiveEntry>> onTick;
    private final long millis;
    private final Clock clock;

    private ScheduledExecutorService executor; // dijaga oleh monitor this
    private volatile Object runToken;          // penanda sesi start() yang sedang sah
    private volatile Throwable lastError;

    /**
     * @param activeSupplier penyedia transaksi ACTIVE (mis. {@code service::getActiveTransactions})
     * @param onTick         penerima snapshot tiap tick (dipanggil di thread updater)
     * @param millis         jeda antar tick dalam milidetik (1000 untuk GUI), harus &gt; 0
     * @param clock          sumber waktu
     */
    public LiveDurationUpdater(Supplier<List<Transaction>> activeSupplier,
                               Consumer<List<LiveEntry>> onTick,
                               long millis,
                               Clock clock) {
        if (activeSupplier == null || onTick == null || clock == null) {
            throw new IllegalArgumentException("Supplier, callback, dan clock wajib diisi");
        }
        if (millis <= 0) {
            throw new IllegalArgumentException("Interval harus lebih dari 0 ms");
        }
        this.activeSupplier = activeSupplier;
        this.onTick = onTick;
        this.millis = millis;
        this.clock = clock;
    }

    /** Memulai tick (tick pertama segera). Tidak berefek bila sudah berjalan. */
    public synchronized void start() {
        if (executor != null) {
            return;
        }
        lastError = null;
        Object token = new Object();
        ScheduledExecutorService ex = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, THREAD_NAME);
            t.setDaemon(true);
            return t;
        });
        runToken = token;
        executor = ex;
        ex.scheduleWithFixedDelay(() -> tick(token), 0, millis, TimeUnit.MILLISECONDS);
    }

    /** Menghentikan tick. Aman dipanggil berulang atau sebelum start. Dapat di-start lagi. */
    public synchronized void stop() {
        if (executor == null) {
            return;
        }
        runToken = null; // tick yang masih berjalan tidak lagi memanggil callback
        executor.shutdownNow();
        executor = null;
    }

    public synchronized boolean isRunning() {
        return executor != null;
    }

    /**
     * @return exception terakhir dari supplier/callback sejak start() terakhir, atau null.
     *         Tidak dihapus oleh tick yang sukses.
     */
    public Throwable getLastError() {
        return lastError;
    }

    private void tick(Object token) {
        if (runToken != token) {
            return;
        }
        try {
            List<Transaction> active = activeSupplier.get();
            LocalDateTime now = LocalDateTime.now(clock);

            List<LiveEntry> entries = new ArrayList<>();
            if (active != null) {
                for (Transaction t : active) {
                    if (t != null) {
                        entries.add(new LiveEntry(t, elapsed(t.getEntryTime(), now)));
                    }
                }
            }
            if (runToken != token) { // stop() terjadi saat menghitung
                return;
            }
            onTick.accept(List.copyOf(entries));
        } catch (RuntimeException e) {
            lastError = e;
            LOG.log(Level.WARNING, "Tick LiveDurationUpdater gagal; tick berikutnya tetap berjalan", e);
        }
    }

    /** Durasi tidak pernah negatif walau clock mundur. */
    private static Duration elapsed(LocalDateTime entry, LocalDateTime now) {
        Duration d = Duration.between(entry, now);
        return d.isNegative() ? Duration.ZERO : d;
    }
}

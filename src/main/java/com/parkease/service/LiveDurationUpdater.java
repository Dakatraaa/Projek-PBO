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

// menghitung durasi parkir tiap beberapa saat pakai thread terpisah
public final class LiveDurationUpdater {

    private static final Logger LOG = Logger.getLogger(LiveDurationUpdater.class.getName());
    private static final String THREAD_NAME = "parkease-live-updater";

    private final Supplier<List<Transaction>> activeSupplier;
    private final Consumer<List<LiveEntry>> onTick;
    private final long millis;
    private final Clock clock;

    // thread yang menjalankan tick
    private ScheduledExecutorService executor;
    // penanda sesi start supaya tick lama diabaikan
    private volatile Object runToken;
    // error terakhir (kalau ada)
    private volatile Throwable lastError;

    // constructor, interval harus lebih dari 0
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

    // mulai tick, kalau sudah jalan tidak membuat thread baru
    public synchronized void start() {
        if (executor != null) {
            return;
        }
        lastError = null;
        Object token = new Object();
        // thread daemon supaya tidak menahan program saat ditutup
        ScheduledExecutorService ex = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, THREAD_NAME);
            t.setDaemon(true);
            return t;
        });
        runToken = token;
        executor = ex;
        ex.scheduleWithFixedDelay(() -> tick(token), 0, millis, TimeUnit.MILLISECONDS);
    }

    // hentikan tick, boleh dipanggil berkali-kali
    public synchronized void stop() {
        if (executor == null) {
            return;
        }
        runToken = null;
        executor.shutdownNow();
        executor = null;
    }

    // true kalau sedang berjalan
    public synchronized boolean isRunning() {
        return executor != null;
    }

    // ambil error terakhir dari tick
    public Throwable getLastError() {
        return lastError;
    }

    // dijalankan tiap interval: ambil data lalu hitung durasi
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
            if (runToken != token) {
                return;
            }
            onTick.accept(List.copyOf(entries));
        } catch (RuntimeException e) {
            // error dicatat saja, tick berikutnya tetap jalan
            lastError = e;
            LOG.log(Level.WARNING, "Tick LiveDurationUpdater gagal; tick berikutnya tetap berjalan", e);
        }
    }

    // durasi tidak boleh negatif
    private static Duration elapsed(LocalDateTime entry, LocalDateTime now) {
        Duration d = Duration.between(entry, now);
        return d.isNegative() ? Duration.ZERO : d;
    }
}

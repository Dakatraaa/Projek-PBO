package com.parkease.service;

import com.parkease.model.Transaction;
import com.parkease.model.TransactionStatus;
import com.parkease.model.VehicleType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

class LiveDurationUpdaterTest {

    private static final long TICK_MS = 20; // khusus test (PRD 8.2)
    private static final long WAIT_SECONDS = 3;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-11-10T10:10:00Z"));
    private final BlockingQueue<List<LiveEntry>> ticks = new LinkedBlockingQueue<>();
    private LiveDurationUpdater updater;

    private static final Transaction ACTIVE_TX = new Transaction("TRX-00001", "AD1234AB", VehicleType.MOBIL,
            "C-01", LocalDateTime.of(2026, 11, 10, 8, 0, 0), null, 0L, TransactionStatus.ACTIVE);

    @AfterEach
    void tearDown() {
        if (updater != null) {
            updater.stop();
        }
    }

    // ---------- helpers

    private LiveDurationUpdater create(Supplier<List<Transaction>> supplier, Consumer<List<LiveEntry>> consumer) {
        updater = new LiveDurationUpdater(supplier, consumer, TICK_MS, clock);
        return updater;
    }

    private LiveDurationUpdater createDefault() {
        return create(() -> List.of(ACTIVE_TX), ticks::add);
    }

    private List<LiveEntry> awaitTick(Predicate<List<LiveEntry>> condition) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(WAIT_SECONDS);
        while (true) {
            long left = deadline - System.nanoTime();
            assertTrue(left > 0, "timeout menunggu tick yang sesuai");
            List<LiveEntry> got = ticks.poll(left, TimeUnit.NANOSECONDS);
            assertNotNull(got, "timeout menunggu tick");
            if (condition.test(got)) {
                return got;
            }
        }
    }

    private List<LiveEntry> awaitAnyTick() throws InterruptedException {
        return awaitTick(t -> true);
    }

    /** Clock yang dapat dimajukan secara manual (PRD 13.1). */
    private static final class MutableClock extends Clock {
        private volatile Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    // ---------- perilaku tick

    @Test
    void tickDeliversEntryWithDurationFromClock() throws InterruptedException {
        createDefault().start();

        List<LiveEntry> entries = awaitAnyTick();

        assertEquals(1, entries.size());
        LiveEntry e = entries.get(0);
        assertEquals("AD1234AB", e.getPlate());
        assertEquals(Duration.ofHours(2).plusMinutes(10), e.getDuration());
    }

    @Test
    void durationFollowsClockNotManualCounter() throws InterruptedException {
        createDefault().start();
        awaitAnyTick();

        clock.advance(Duration.ofMinutes(5));

        List<LiveEntry> later = awaitTick(l -> l.get(0).getDuration()
                .equals(Duration.ofHours(2).plusMinutes(15)));
        assertEquals(Duration.ofHours(2).plusMinutes(15), later.get(0).getDuration());
    }

    @Test
    void durationNeverNegativeWhenClockIsBeforeEntry() throws InterruptedException {
        clock.advance(Duration.ofHours(-5)); // 05:10, sebelum entry 08:00
        createDefault().start();

        assertEquals(Duration.ZERO, awaitAnyTick().get(0).getDuration());
    }

    @Test
    void emptyActiveListDeliversEmptyTick() throws InterruptedException {
        create(List::of, ticks::add).start();
        assertTrue(awaitAnyTick().isEmpty());
    }

    @Test
    void nullFromSupplierTreatedAsEmpty() throws InterruptedException {
        create(() -> null, ticks::add).start();
        assertTrue(awaitAnyTick().isEmpty());
    }

    @Test
    void deliveredListIsImmutableSnapshot() throws InterruptedException {
        createDefault().start();
        List<LiveEntry> entries = awaitAnyTick();
        assertThrows(UnsupportedOperationException.class, () -> entries.add(null));
    }

    // ---------- lifecycle

    @Test
    void isRunningFollowsLifecycle() {
        createDefault();
        assertFalse(updater.isRunning());
        updater.start();
        assertTrue(updater.isRunning());
        updater.stop();
        assertFalse(updater.isRunning());
    }

    @Test
    void stopWithoutStartIsSafe() {
        createDefault();
        assertDoesNotThrow(updater::stop);
        assertFalse(updater.isRunning());
    }

    @Test
    void startTwiceUsesOnlyOneThread() throws InterruptedException {
        Set<Thread> threads = ConcurrentHashMap.newKeySet();
        create(() -> List.of(ACTIVE_TX), list -> {
            threads.add(Thread.currentThread());
            ticks.add(list);
        });

        updater.start();
        updater.start();
        for (int i = 0; i < 5; i++) {
            awaitAnyTick();
        }

        assertEquals(1, threads.size(), "start kedua tidak boleh membuat thread baru");
        assertTrue(updater.isRunning());
    }

    @Test
    void stopPreventsFurtherTicks() throws InterruptedException {
        createDefault().start();
        awaitAnyTick();

        updater.stop();
        Thread.sleep(100);   // beri waktu tick yang sempat berjalan
        ticks.clear();
        Thread.sleep(150);   // jauh lebih lama dari interval 20 ms

        assertTrue(ticks.isEmpty(), "tidak boleh ada tick setelah stop");
    }

    @Test
    void canRestartAfterStop() throws InterruptedException {
        createDefault().start();
        awaitAnyTick();
        updater.stop();
        ticks.clear();

        updater.start();

        assertTrue(updater.isRunning());
        awaitAnyTick();
    }

    @Test
    void updaterThreadIsDaemon() throws InterruptedException {
        AtomicBoolean daemon = new AtomicBoolean(false);
        create(() -> List.of(ACTIVE_TX), list -> {
            daemon.set(Thread.currentThread().isDaemon());
            ticks.add(list);
        });

        updater.start();
        awaitAnyTick();

        assertTrue(daemon.get());
    }

    // ---------- ketahanan terhadap error

    @Test
    void callbackExceptionIsRecordedAndTicksContinue() throws InterruptedException {
        AtomicInteger calls = new AtomicInteger();
        CountDownLatch threeCalls = new CountDownLatch(3);
        create(() -> List.of(ACTIVE_TX), list -> {
            int n = calls.incrementAndGet();
            threeCalls.countDown();
            if (n == 1) {
                throw new IllegalStateException("boom");
            }
        });

        updater.start();

        assertTrue(threeCalls.await(WAIT_SECONDS, TimeUnit.SECONDS), "tick harus lanjut setelah exception");
        assertInstanceOf(IllegalStateException.class, updater.getLastError());
        assertTrue(updater.isRunning());
    }

    @Test
    void supplierExceptionIsRecordedAndTicksContinue() throws InterruptedException {
        AtomicInteger calls = new AtomicInteger();
        create(() -> {
            if (calls.incrementAndGet() == 1) {
                throw new IllegalStateException("supplier gagal");
            }
            return List.of(ACTIVE_TX);
        }, ticks::add);

        updater.start();

        assertEquals(1, awaitAnyTick().size(), "tick sukses harus tetap datang setelah error");
        assertNotNull(updater.getLastError());
        assertEquals("supplier gagal", updater.getLastError().getMessage());
    }

    @Test
    void lastErrorIsNullInitially() {
        createDefault();
        assertNull(updater.getLastError());
    }

    // ---------- konstruktor

    @Test
    void constructorRejectsInvalidArguments() {
        Supplier<List<Transaction>> s = List::of;
        Consumer<List<LiveEntry>> c = l -> { };
        assertThrows(IllegalArgumentException.class, () -> new LiveDurationUpdater(null, c, 10, clock));
        assertThrows(IllegalArgumentException.class, () -> new LiveDurationUpdater(s, null, 10, clock));
        assertThrows(IllegalArgumentException.class, () -> new LiveDurationUpdater(s, c, 10, null));
        assertThrows(IllegalArgumentException.class, () -> new LiveDurationUpdater(s, c, 0, clock));
        assertThrows(IllegalArgumentException.class, () -> new LiveDurationUpdater(s, c, -5, clock));
    }
}

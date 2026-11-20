package com.parkease.service;

import com.parkease.model.*;
import com.parkease.storage.DataStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

/** Tes kontrak core menggunakan fake agar tidak bergantung pada implementasi A2/A3. */
class ParkingServiceTest {
    private final MemoryStore store = new MemoryStore();
    private final FakeSlots slots = new FakeSlots();
    private final MutableClock clock = new MutableClock();
    private final AtomicInteger events = new AtomicInteger();
    private final FakeFees fees = new FakeFees();
    private ParkingService service;

    @BeforeEach
    void setUp() throws IOException {
        service = newService();
        service.addListener(events::incrementAndGet);
        service.init();
    }

    private ParkingService newService() {
        return new ParkingService(slots, fees,
                raw -> {
                    if (raw == null || raw.isBlank()) {
                        throw new ParkingException("Nomor polisi wajib diisi");
                    }
                    return raw.replaceAll("\\s", "").toUpperCase(Locale.ROOT);
                }, store, clock);
    }

    @Test
    void checkInPersistsNormalizedPlateVehicleAndWholeSecondTime() throws Exception {
        clock.instant = clock.instant.plusNanos(123456789);
        Transaction active = service.checkIn(" ad 1234 ab ", VehicleType.MOBIL);
        assertEquals("TRX-00001", active.getId());
        assertEquals("AD1234AB", active.getPlate());
        assertEquals(TransactionStatus.ACTIVE, active.getStatus());
        assertEquals("C-01", active.getSlotCode());
        assertEquals(LocalDateTime.of(2026, 11, 10, 8, 0), active.getEntryTime());
        assertInstanceOf(CarVehicle.class, slots.lastVehicle);
        assertEquals(List.of(active), store.saved);
        assertEquals(1, events.get());
        assertEquals(active, service.findActive("ad 1234 ab").orElseThrow());
    }

    @Test
    void duplicatePlateRejectedBeforeAllocatingOrSaving() throws Exception {
        service.checkIn("AD1234AB", VehicleType.MOBIL);
        ParkingException error = assertThrows(ParkingException.class,
                () -> service.checkIn(" ad 1234 ab ", VehicleType.MOTOR));
        assertEquals("Kendaraan dengan nomor polisi AD1234AB masih parkir", error.getMessage());
        assertEquals(1, slots.allocations);
        assertEquals(1, store.saves);
        assertEquals(1, events.get());
    }

    @Test
    void invalidInputDoesNotMutateState() {
        assertThrows(ParkingException.class, () -> service.checkIn(" ", VehicleType.MOBIL));
        assertTrue(service.findActive(" ").isEmpty());
        assertEquals(0, slots.allocations);
        assertEquals(0, store.saves);
    }

    @Test
    void fullSlotDoesNotConsumeIdOrSave() throws Exception {
        service.checkIn("B1AA", VehicleType.MOBIL);
        assertEquals("Slot untuk Mobil sudah penuh", assertThrows(ParkingException.class,
                () -> service.checkIn("B2AA", VehicleType.MOBIL)).getMessage());
        assertEquals("TRX-00002", service.checkIn("B3AA", VehicleType.MOTOR).getId());
        assertEquals(2, store.saves);
    }

    @Test
    void failedCheckInRollsBackTransactionSlotIdAndDoesNotNotify() throws Exception {
        store.failSave = true;
        ParkingException error = assertThrows(ParkingException.class,
                () -> service.checkIn("B1AA", VehicleType.MOBIL));
        assertEquals("Gagal menyimpan data transaksi", error.getMessage());
        assertInstanceOf(IOException.class, error.getCause());
        assertTrue(service.getHistory().isEmpty());
        assertEquals(0, slots.used());
        assertEquals(0, events.get());
        store.failSave = false;
        assertEquals("TRX-00001", service.checkIn("B1AA", VehicleType.MOBIL).getId());
    }

    @Test
    void previewCreatesDoneSnapshotWithoutMutationSaveOrEvent() throws Exception {
        Transaction active = service.checkIn("B1AA", VehicleType.MOBIL);
        clock.advance(Duration.ofMinutes(130));
        Transaction preview = service.previewCheckOut("b1aa");
        assertNotSame(active, preview);
        assertEquals(TransactionStatus.DONE, preview.getStatus());
        assertEquals(5000L, preview.getFee());
        assertEquals(Duration.ofMinutes(130), fees.duration);
        assertInstanceOf(CarVehicle.class, fees.vehicle);
        assertEquals(List.of(active), service.getHistory());
        assertEquals(List.of(active), store.saved);
        assertEquals(1, slots.used());
        assertEquals(1, store.saves);
        assertEquals(1, events.get());
    }

    @Test
    void checkoutPersistsDoneBeforeReleasingSlotAndAllowsPlateToReturn() throws Exception {
        Transaction active = service.checkIn("B1AA", VehicleType.MOBIL);
        store.beforeSave = () -> assertEquals(1, slots.used());
        clock.advance(Duration.ofHours(1));
        Transaction done = service.checkOut("B1AA", 5000L);
        assertEquals(active.getId(), done.getId());
        assertEquals(TransactionStatus.DONE, done.getStatus());
        assertEquals(List.of(done), store.saved);
        assertEquals(0, slots.used());
        assertTrue(service.findActive("B1AA").isEmpty());
        assertEquals(2, events.get());
        store.beforeSave = () -> {};
        assertEquals("TRX-00002", service.checkIn("B1AA", VehicleType.MOBIL).getId());
        assertEquals(2, service.getHistory().size());
    }

    @Test
    void failedCheckoutKeepsActiveAndOccupiedWithoutEvent() throws Exception {
        Transaction active = service.checkIn("B1AA", VehicleType.MOBIL);
        store.failSave = true;
        assertEquals("Gagal menyimpan data transaksi", assertThrows(ParkingException.class,
                () -> service.checkOut("B1AA", 5000L)).getMessage());
        assertEquals(List.of(active), service.getHistory());
        assertEquals(List.of(active), store.saved);
        assertEquals(1, slots.used());
        assertEquals(1, events.get());
    }

    @Test
    void changedFeeRejectsCheckoutUntilPreviewIsConfirmedAgain() throws Exception {
        service.checkIn("B1AA", VehicleType.MOBIL);
        long oldFee = service.previewCheckOut("B1AA").getFee();
        clock.advance(Duration.ofSeconds(1));
        fees.amount = 8000L;
        assertEquals("Biaya parkir berubah. Silakan pratinjau ulang",
                assertThrows(ParkingException.class, () -> service.checkOut("B1AA", oldFee)).getMessage());
        assertEquals(1, store.saves);
        assertEquals(1, slots.used());
        assertEquals(1, events.get());
        assertEquals(8000L, service.checkOut("B1AA", service.previewCheckOut("B1AA").getFee()).getFee());
    }

    @Test
    void missingPlateAndBackwardClockRejectWithoutMutation() throws Exception {
        assertEquals("Kendaraan dengan nomor polisi B1AA tidak ditemukan",
                assertThrows(ParkingException.class, () -> service.previewCheckOut("B1AA")).getMessage());
        assertThrows(ParkingException.class, () -> service.checkOut("B1AA", 5000L));
        service.checkIn("B1AA", VehicleType.MOBIL);
        clock.advance(Duration.ofSeconds(-1));
        String message = "Waktu keluar tidak boleh lebih awal dari waktu masuk";
        assertEquals(message, assertThrows(ParkingException.class,
                () -> service.previewCheckOut("B1AA")).getMessage());
        assertEquals(message, assertThrows(ParkingException.class,
                () -> service.checkOut("B1AA", 5000L)).getMessage());
        assertEquals(1, store.saves);
        assertEquals(1, events.get());
    }

    @Test
    void initRestoresOnlyActiveAndContinuesLargestIdRegardlessOfOrder() throws Exception {
        LocalDateTime entry = LocalDateTime.now(clock).minusHours(1);
        Transaction done = Transaction.createActive("TRX-00042", "B9AA", VehicleType.MOBIL, "C-01", entry)
                .complete(entry.plusMinutes(1), 5000L);
        Transaction active = Transaction.createActive("TRX-00003", "B1AA", VehicleType.MOBIL, "C-01", entry);
        store.saved = List.of(done, active);
        service = newService();
        service.init();
        assertEquals(List.of(active), service.getActiveTransactions());
        assertEquals("B1AA", slots.getAllSlots().get(1).getPlate());
        assertEquals(1, slots.restores);
        service.init();
        assertEquals(1, slots.restores);
        assertEquals("TRX-00043", service.checkIn("B2AA", VehicleType.MOTOR).getId());
    }

    @Test
    void failedRestoreRollsBackEarlierSlotsAndAllowsCleanRetry() throws Exception {
        LocalDateTime entry = LocalDateTime.now(clock).minusHours(1);
        Transaction motor = Transaction.createActive("TRX-00001", "B1AA",
                VehicleType.MOTOR, "M-01", entry);
        Transaction car = Transaction.createActive("TRX-00002", "B2AA",
                VehicleType.MOBIL, "C-01", entry);
        store.saved = List.of(motor, car);
        slots.failRestoreAt = 2;
        service = newService();

        IOException failure = assertThrows(IOException.class, service::init);
        assertEquals("Data transaksi tidak valid pada baris 3", failure.getMessage());
        assertTrue(service.getHistory().isEmpty());
        assertEquals(0, slots.used());
        assertThrows(ParkingException.class, () -> service.checkIn("B3AA", VehicleType.TRUK));
        assertEquals(0, store.saves);

        slots.failRestoreAt = 0;
        service.init();
        assertEquals(List.of(motor, car), service.getActiveTransactions());
        assertEquals(2, slots.used());
        assertEquals("TRX-00003", service.checkIn("B3AA", VehicleType.TRUK).getId());
    }

    @Test
    void loadFailureAndUninitializedServiceCannotWrite() {
        service = newService();
        assertThrows(ParkingException.class, () -> service.checkIn("B1AA", VehicleType.MOBIL));
        store.failLoad = true;
        assertThrows(IOException.class, service::init);
        assertThrows(ParkingException.class, () -> service.checkIn("B1AA", VehicleType.MOBIL));
        assertThrows(ParkingException.class, () -> service.checkOut("B1AA", 5000L));
        assertEquals(0, store.saves);
        assertEquals(0, slots.allocations);
    }

    @Test
    void snapshotsRemainUnchangedAndUnmodifiable() throws Exception {
        List<Transaction> emptyHistory = service.getHistory();
        List<ParkingSlot> emptySlots = service.getAllSlots();
        service.checkIn("B1AA", VehicleType.MOBIL);
        List<Transaction> active = service.getActiveTransactions();
        assertThrows(UnsupportedOperationException.class, active::clear);
        assertThrows(UnsupportedOperationException.class, () -> service.getHistory().clear());
        assertThrows(UnsupportedOperationException.class, emptySlots::clear);
        service.checkOut("B1AA", 5000L);
        assertTrue(emptyHistory.isEmpty());
        assertTrue(emptySlots.stream().noneMatch(ParkingSlot::isOccupied));
        assertTrue(active.get(0).isActive());
    }

    @Test
    void listenerRunsAfterSaveOutsideStateLockAndOtherListenersSurviveException() throws Exception {
        ExecutorService reader = Executors.newSingleThreadExecutor();
        AtomicInteger observed = new AtomicInteger();
        try {
            service.addListener(() -> { throw new IllegalStateException("callback gagal"); });
            service.addListener(() -> {
                assertEquals(1, store.saved.size());
                try {
                    observed.set(reader.submit(() -> service.getHistory().size()).get(2, TimeUnit.SECONDS));
                } catch (Exception e) {
                    fail("Listener masih memegang state lock", e);
                }
            });
            service.checkIn("B1AA", VehicleType.MOBIL);
            assertEquals(1, observed.get());
            assertEquals(1, events.get());
        } finally {
            reader.shutdownNow();
        }
    }

    @Test
    void simultaneousCheckInsOfSamePlateOnlySaveOnce() throws Exception {
        ExecutorService workers = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> attempt = () -> {
            ready.countDown();
            if (!start.await(2, TimeUnit.SECONDS)) throw new AssertionError("Start timeout");
            try {
                service.checkIn("B1AA", VehicleType.MOBIL);
                return true;
            } catch (ParkingException expected) {
                assertEquals("Kendaraan dengan nomor polisi B1AA masih parkir", expected.getMessage());
                return false;
            }
        };
        try {
            Future<Boolean> first = workers.submit(attempt);
            Future<Boolean> second = workers.submit(attempt);
            assertTrue(ready.await(2, TimeUnit.SECONDS));
            start.countDown();
            assertNotEquals(first.get(3, TimeUnit.SECONDS), second.get(3, TimeUnit.SECONDS));
            assertEquals(1, store.saves);
            assertEquals(1, slots.used());
            assertEquals(1, events.get());
        } finally {
            start.countDown();
            workers.shutdownNow();
        }
    }

    @Test
    void failedCheckInPreservesEarlierHistorySlotsAndNextId() throws Exception {
        service.checkIn("B1AA", VehicleType.MOBIL);
        service.checkOut("B1AA", 5000L);
        service.checkIn("B2AA", VehicleType.MOTOR);
        List<Transaction> history = service.getHistory();
        List<ParkingSlot> beforeSlots = service.getAllSlots();
        int beforeEvents = events.get();
        store.failSave = true;
        assertThrows(ParkingException.class, () -> service.checkIn("B3AA", VehicleType.TRUK));
        assertEquals(history, service.getHistory());
        assertEquals(history, store.saved);
        assertEquals(beforeSlots, service.getAllSlots());
        assertEquals(beforeEvents, events.get());
        store.failSave = false;
        assertEquals("TRX-00003", service.checkIn("B3AA", VehicleType.TRUK).getId());
    }

    @Test
    void failedCheckoutCanBeRetriedAndListenerSeesPersistedDoneWithReleasedSlot() throws Exception {
        Transaction active = service.checkIn("B1AA", VehicleType.MOBIL);
        service.checkIn("B2AA", VehicleType.MOTOR);
        List<Transaction> history = service.getHistory();
        List<ParkingSlot> beforeSlots = service.getAllSlots();
        store.failSave = true;
        ParkingException failure = assertThrows(ParkingException.class,
                () -> service.checkOut("B1AA", 5000L));
        assertInstanceOf(IOException.class, failure.getCause());
        assertEquals(history, service.getHistory());
        assertEquals(beforeSlots, service.getAllSlots());
        assertEquals(history, store.saved);
        assertEquals(2, events.get());
        AtomicInteger observed = new AtomicInteger();
        service.addListener(() -> {
            assertEquals(service.getHistory(), store.saved);
            assertTrue(service.findActive("B1AA").isEmpty());
            assertEquals(1, slots.used());
            assertEquals(TransactionStatus.DONE, store.saved.get(0).getStatus());
            observed.incrementAndGet();
        });
        store.failSave = false;
        assertEquals(active.getId(), service.checkOut("B1AA", 5000L).getId());
        assertEquals(1, observed.get());
        assertEquals(3, events.get());
    }

    @Test
    void unexpectedStoreFailureAlsoRollsBackBothOperations() throws Exception {
        IllegalStateException diskFailure = new IllegalStateException("Storage gagal secara tak terduga");
        store.beforeSave = () -> { throw diskFailure; };
        ParkingException entryFailure = assertThrows(ParkingException.class,
                () -> service.checkIn("B1AA", VehicleType.MOBIL));
        assertSame(diskFailure, entryFailure.getCause());
        assertTrue(service.getHistory().isEmpty());
        assertEquals(0, slots.used());
        assertEquals(0, events.get());
        store.beforeSave = () -> {};
        Transaction active = service.checkIn("B1AA", VehicleType.MOBIL);
        assertEquals("TRX-00001", active.getId());
        store.beforeSave = () -> { throw diskFailure; };
        ParkingException exitFailure = assertThrows(ParkingException.class,
                () -> service.checkOut("B1AA", 5000L));
        assertSame(diskFailure, exitFailure.getCause());
        assertEquals(List.of(active), service.getHistory());
        assertEquals(List.of(active), store.saved);
        assertEquals(1, slots.used());
        assertEquals(1, events.get());
    }

    @Test
    void listenerCanTriggerAnotherMutationFromAnotherThreadWithoutDeadlock() throws Exception {
        ExecutorService worker = Executors.newSingleThreadExecutor();
        AtomicBoolean firstEvent = new AtomicBoolean(true);
        try {
            service.addListener(() -> {
                if (firstEvent.compareAndSet(true, false)) {
                    try {
                        Transaction nested = worker.submit(() -> service.checkIn("B2AA", VehicleType.MOTOR))
                                .get(2, TimeUnit.SECONDS);
                        assertEquals("TRX-00002", nested.getId());
                    } catch (Exception e) {
                        fail("Listener tidak boleh menahan lock selama callback", e);
                    }
                }
            });
            Transaction first = service.checkIn("B1AA", VehicleType.MOBIL);
            assertEquals("TRX-00001", first.getId());
            assertEquals(2, service.getActiveTransactions().size());
            assertEquals(2, store.saves);
            assertEquals(2, events.get());
        } finally {
            worker.shutdownNow();
        }
    }

    @Test
    void eventIsNotEmittedWhileSaveIsStillRunning() throws Exception {
        ExecutorService worker = Executors.newSingleThreadExecutor();
        CountDownLatch saving = new CountDownLatch(1);
        CountDownLatch proceed = new CountDownLatch(1);
        store.beforeSave = () -> {
            saving.countDown();
            try {
                if (!proceed.await(3, TimeUnit.SECONDS)) throw new AssertionError("Save timeout");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        };
        try {
            Future<Transaction> result = worker.submit(() -> service.checkIn("B1AA", VehicleType.MOBIL));
            assertTrue(saving.await(2, TimeUnit.SECONDS));
            assertEquals(0, events.get());
            assertFalse(result.isDone());
            proceed.countDown();
            assertEquals("TRX-00001", result.get(2, TimeUnit.SECONDS).getId());
            assertEquals(1, events.get());
        } finally {
            proceed.countDown();
            worker.shutdownNow();
        }
    }

    @Test
    void fatalListenerErrorIsNotSwallowedOrTreatedAsSaveFailure() {
        AssertionError fatal = new AssertionError("Simulasi error fatal callback");
        service.addListener(() -> { throw fatal; });
        assertSame(fatal, assertThrows(AssertionError.class,
                () -> service.checkIn("B1AA", VehicleType.MOBIL)));
        assertEquals(1, service.getHistory().size());
        assertEquals(service.getHistory(), store.saved);
        assertEquals(1, slots.used());
        assertEquals(1, events.get());
    }

    @Test
    void clearInactiveTransactionsRemovesOnlyDoneTransactions() throws Exception {
        service.checkIn("B1111AA", VehicleType.MOBIL);
        clock.advance(Duration.ofHours(2));
        service.checkIn("B2222BB", VehicleType.MOTOR);
        clock.advance(Duration.ofHours(1));
        service.checkOut("B1111AA", 5000L);

        // Sebelum clear: 1 aktif (B2222BB), 1 selesai (B1111AA)
        int initialEvents = events.get();
        int removed = service.clearInactiveTransactions();
        assertEquals(1, removed);
        assertEquals(initialEvents + 1, events.get());
        assertTrue(service.findActive("B2222BB").isPresent());
        assertTrue(service.findActive("B1111AA").isEmpty());
        assertEquals(1, store.saved.size());
        assertEquals("B2222BB", store.saved.get(0).getPlate());

        // Pemanggilan kedua ketika tidak ada transaksi selesai mengembalikan 0 tanpa trigger event
        int secondRemoved = service.clearInactiveTransactions();
        assertEquals(0, secondRemoved);
        assertEquals(initialEvents + 1, events.get());
    }

    private static final class MemoryStore implements DataStore {
        List<Transaction> saved = List.of();
        boolean failLoad;
        boolean failSave;
        int saves;
        Runnable beforeSave = () -> {};

        public List<Transaction> load() throws IOException {
            if (failLoad) throw new IOException("Data transaksi tidak valid pada baris 2");
            return List.copyOf(saved);
        }

        public void save(List<Transaction> all) throws IOException {
            beforeSave.run();
            if (failSave) throw new IOException("Simulasi disk gagal");
            saved = List.copyOf(all);
            saves++;
        }
    }

    private static final class MutableClock extends Clock {
        Instant instant = Instant.parse("2026-11-10T01:00:00Z");
        public ZoneId getZone() { return ZoneId.of("Asia/Jakarta"); }
        public Clock withZone(ZoneId zone) { return Clock.fixed(instant, zone); }
        public Instant instant() { return instant; }
        void advance(Duration duration) { instant = instant.plus(duration); }
    }

    private static final class FakeFees implements FeeCalculator {
        long amount = 5000L;
        Vehicle vehicle;
        Duration duration;
        public long calculate(Vehicle vehicle, Duration duration) {
            this.vehicle = vehicle;
            this.duration = duration;
            return amount;
        }
    }

    /** Satu slot per jenis, cukup untuk menguji orkestrasi tanpa menguji ulang aturan A2. */
    private static final class FakeSlots implements SlotAllocator {
        final Map<String, ParkingSlot> state = new LinkedHashMap<>();
        Vehicle lastVehicle;
        int allocations;
        int restores;
        int restoreAttempts;
        int failRestoreAt;

        FakeSlots() {
            for (VehicleType type : VehicleType.values()) {
                String code = type.getSlotPrefix() + "-01";
                state.put(code, new ParkingSlot(code, type));
            }
        }

        public ParkingSlot allocate(Vehicle vehicle) throws ParkingException {
            lastVehicle = vehicle;
            ParkingSlot slot = state.get(vehicle.getType().getSlotPrefix() + "-01");
            if (slot.isOccupied()) throw new ParkingException("Slot untuk " + vehicle.getType().getLabel() + " sudah penuh");
            ParkingSlot occupied = new ParkingSlot(slot.getCode(), slot.getType(), vehicle.getPlate());
            state.put(slot.getCode(), occupied);
            allocations++;
            return occupied;
        }

        public void release(String code) {
            ParkingSlot slot = state.get(code);
            state.put(code, new ParkingSlot(code, slot.getType()));
        }

        public void restore(String code, String plate) {
            restoreAttempts++;
            if (restoreAttempts == failRestoreAt) {
                throw new IllegalStateException("Simulasi gagal memulihkan slot");
            }
            ParkingSlot slot = state.get(code);
            state.put(code, new ParkingSlot(code, slot.getType(), plate));
            restores++;
        }

        public List<ParkingSlot> getAllSlots() { return List.copyOf(state.values()); }
        public int total() { return state.size(); }
        public int used() { return (int) state.values().stream().filter(ParkingSlot::isOccupied).count(); }
        public int free() { return total() - used(); }
    }
}

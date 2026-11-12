package com.parkease.storage;

import com.parkease.model.Transaction;
import com.parkease.model.TransactionStatus;
import com.parkease.model.VehicleType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FileDataStoreTest {

    private static final String H = FileDataStore.HEADER;
    private static final String DONE_LINE =
            "TRX-00001,AD1234AB,MOBIL,C-01,2026-11-10T08:00:00,2026-11-10T10:10:00,11000,DONE";
    private static final String ACTIVE_LINE =
            "TRX-00002,B777XYZ,MOTOR,M-03,2026-11-10T09:30:00,,0,ACTIVE";

    @TempDir
    Path dir;

    private Path csv;
    private FileDataStore store;

    @BeforeEach
    void setUp() {
        csv = dir.resolve("data").resolve("transactions.csv");
        store = new FileDataStore(csv);
    }

    // ---------- helpers

    private void write(String... lines) throws IOException {
        Files.createDirectories(csv.getParent());
        Files.writeString(csv, String.join("\n", lines) + "\n", StandardCharsets.UTF_8);
    }

    private static Transaction done() {
        return new Transaction("TRX-00001", "AD1234AB", VehicleType.MOBIL, "C-01",
                LocalDateTime.of(2026, 11, 10, 8, 0, 0), LocalDateTime.of(2026, 11, 10, 10, 10, 0),
                11000L, TransactionStatus.DONE);
    }

    private static Transaction active() {
        return new Transaction("TRX-00002", "B777XYZ", VehicleType.MOTOR, "M-03",
                LocalDateTime.of(2026, 11, 10, 9, 30, 0), null, 0L, TransactionStatus.ACTIVE);
    }

    private void assertSameFields(Transaction e, Transaction a) {
        assertEquals(e.getId(), a.getId());
        assertEquals(e.getPlate(), a.getPlate());
        assertEquals(e.getType(), a.getType());
        assertEquals(e.getSlotCode(), a.getSlotCode());
        assertEquals(e.getEntryTime(), a.getEntryTime());
        assertEquals(e.getExitTime(), a.getExitTime());
        assertEquals(e.getFee(), a.getFee());
        assertEquals(e.getStatus(), a.getStatus());
    }

    private void assertCorrupt(int expectedLine) throws IOException {
        String before = Files.readString(csv);
        IOException ex = assertThrows(IOException.class, () -> store.load());
        assertTrue(ex.getMessage().contains("baris " + expectedLine), ex.getMessage());
        assertEquals(before, Files.readString(csv), "load tidak boleh mengubah berkas");
    }

    // ---------- load: berkas kosong / belum ada

    @Test
    void loadFileMissingReturnsEmpty() throws IOException {
        assertTrue(store.load().isEmpty());
        assertFalse(Files.exists(csv), "load tidak boleh membuat berkas");
    }

    @Test
    void loadEmptyFileReturnsEmpty() throws IOException {
        Files.createDirectories(csv.getParent());
        Files.writeString(csv, "");
        assertTrue(store.load().isEmpty());
    }

    @Test
    void loadHeaderOnlyReturnsEmpty() throws IOException {
        write(H);
        assertTrue(store.load().isEmpty());
    }

    // ---------- round-trip

    @Test
    void saveThenLoadRoundTrip() throws IOException {
        store.save(List.of(done(), active()));
        List<Transaction> loaded = store.load();
        assertEquals(2, loaded.size());
        assertSameFields(done(), loaded.get(0));
        assertSameFields(active(), loaded.get(1));
    }

    @Test
    void saveWritesExactCsvFormatWithSeconds() throws IOException {
        // detik 00 tidak boleh hilang (LocalDateTime.toString() akan membuangnya)
        store.save(List.of(done(), active()));
        assertEquals(String.join("\n", H, DONE_LINE, ACTIVE_LINE) + "\n", Files.readString(csv));
    }

    @Test
    void loadAcceptsKnownGoodFile() throws IOException {
        write(H, DONE_LINE, ACTIVE_LINE);
        List<Transaction> loaded = store.load();
        assertSameFields(done(), loaded.get(0));
        assertSameFields(active(), loaded.get(1));
    }

    @Test
    void loadToleratesCrLfLineEndings() throws IOException {
        Files.createDirectories(csv.getParent());
        Files.writeString(csv, String.join("\r\n", H, DONE_LINE) + "\r\n");
        assertEquals(1, store.load().size());
    }

    // ---------- load: strict, baris rusak

    @Test
    void badHeaderFailsAtLine1() throws IOException {
        write("id,plate", DONE_LINE);
        assertCorrupt(1);
    }

    @Test
    void wrongColumnCountFailsWithLineNumber() throws IOException {
        write(H, DONE_LINE, "TRX-00002,B777XYZ,MOTOR");
        assertCorrupt(3);
    }

    @Test
    void unknownTypeFails() throws IOException {
        write(H, "TRX-00001,AD1234AB,BUS,C-01,2026-11-10T08:00:00,2026-11-10T10:10:00,11000,DONE");
        assertCorrupt(2);
    }

    @Test
    void badDateFails() throws IOException {
        write(H, "TRX-00001,AD1234AB,MOBIL,C-01,2026-13-40T08:00:00,2026-11-10T10:10:00,11000,DONE");
        assertCorrupt(2);
    }

    @Test
    void nonNumericFeeFails() throws IOException {
        write(H, "TRX-00001,AD1234AB,MOBIL,C-01,2026-11-10T08:00:00,2026-11-10T10:10:00,abc,DONE");
        assertCorrupt(2);
    }

    @Test
    void negativeFeeFails() throws IOException {
        write(H, "TRX-00001,AD1234AB,MOBIL,C-01,2026-11-10T08:00:00,2026-11-10T10:10:00,-5,DONE");
        assertCorrupt(2);
    }

    @Test
    void invalidPlateFails() throws IOException {
        write(H, "TRX-00001,AD-1234,MOBIL,C-01,2026-11-10T08:00:00,2026-11-10T10:10:00,11000,DONE");
        assertCorrupt(2);
    }

    @Test
    void slotPrefixMismatchFails() throws IOException {
        write(H, "TRX-00001,AD1234AB,MOBIL,M-01,2026-11-10T08:00:00,2026-11-10T10:10:00,11000,DONE");
        assertCorrupt(2);
    }

    @Test
    void slotNumberBeyondCapacityFails() throws IOException {
        write(H, "TRX-00001,B1T,TRUK,T-06,2026-11-10T08:00:00,,0,ACTIVE");
        assertCorrupt(2);
    }

    @Test
    void doneWithoutExitTimeFails() throws IOException {
        write(H, "TRX-00001,AD1234AB,MOBIL,C-01,2026-11-10T08:00:00,,11000,DONE");
        assertCorrupt(2);
    }

    @Test
    void doneExitBeforeEntryFails() throws IOException {
        write(H, "TRX-00001,AD1234AB,MOBIL,C-01,2026-11-10T10:00:00,2026-11-10T08:00:00,5000,DONE");
        assertCorrupt(2);
    }

    @Test
    void activeWithExitTimeFails() throws IOException {
        write(H, "TRX-00001,AD1234AB,MOBIL,C-01,2026-11-10T08:00:00,2026-11-10T09:00:00,0,ACTIVE");
        assertCorrupt(2);
    }

    @Test
    void activeWithNonZeroFeeFails() throws IOException {
        write(H, "TRX-00001,AD1234AB,MOBIL,C-01,2026-11-10T08:00:00,,5000,ACTIVE");
        assertCorrupt(2);
    }

    @Test
    void blankLineInsideDataFails() throws IOException {
        write(H, DONE_LINE, "", ACTIVE_LINE);
        assertCorrupt(3);
    }

    // ---------- load: konflik ACTIVE / ID

    @Test
    void duplicateActivePlateFails() throws IOException {
        write(H,
                "TRX-00001,AD1234AB,MOBIL,C-01,2026-11-10T08:00:00,,0,ACTIVE",
                "TRX-00002,AD1234AB,MOBIL,C-02,2026-11-10T09:00:00,,0,ACTIVE");
        assertCorrupt(3);
    }

    @Test
    void duplicateActiveSlotFails() throws IOException {
        write(H,
                "TRX-00001,AD1234AB,MOBIL,C-01,2026-11-10T08:00:00,,0,ACTIVE",
                "TRX-00002,B777XYZ,MOBIL,C-01,2026-11-10T09:00:00,,0,ACTIVE");
        assertCorrupt(3);
    }

    @Test
    void duplicateIdFails() throws IOException {
        write(H, DONE_LINE,
                "TRX-00001,B777XYZ,MOTOR,M-03,2026-11-10T09:30:00,,0,ACTIVE");
        assertCorrupt(3);
    }

    @Test
    void samePlateManyDoneAndOneActiveIsAllowed() throws IOException {
        write(H,
                "TRX-00001,AD1234AB,MOBIL,C-01,2026-11-10T08:00:00,2026-11-10T09:00:00,5000,DONE",
                "TRX-00002,AD1234AB,MOBIL,C-01,2026-11-10T10:00:00,2026-11-10T11:00:00,5000,DONE",
                "TRX-00003,AD1234AB,MOBIL,C-01,2026-11-10T12:00:00,,0,ACTIVE");
        assertEquals(3, store.load().size());
    }

    // ---------- save: backup, tmp, keamanan

    @Test
    void saveCreatesParentFolderAndNoTmpLeft() throws IOException {
        assertFalse(Files.exists(csv.getParent()));
        store.save(List.of(active()));
        assertTrue(Files.isRegularFile(csv));
        assertFalse(Files.exists(csv.resolveSibling("transactions.csv.tmp")));
        assertFalse(Files.exists(csv.resolveSibling("transactions.csv.bak")), "belum ada berkas lama");
    }

    @Test
    void saveKeepsPreviousVersionAsBak() throws IOException {
        store.save(List.of(active()));
        String first = Files.readString(csv);

        store.save(List.of(done(), active()));

        Path bak = csv.resolveSibling("transactions.csv.bak");
        assertTrue(Files.exists(bak));
        assertEquals(first, Files.readString(bak));
        assertEquals(2, store.load().size());
    }

    @Test
    void saveInvalidSnapshotLeavesFileUntouchedAndThrows() throws IOException {
        store.save(List.of(done()));
        String before = Files.readString(csv);

        Transaction dupActive = new Transaction("TRX-00002", "AD1234AB", VehicleType.MOBIL, "C-02",
                LocalDateTime.of(2026, 11, 11, 8, 0, 0), null, 0L, TransactionStatus.ACTIVE);
        Transaction dupActive2 = new Transaction("TRX-00003", "AD1234AB", VehicleType.MOBIL, "C-03",
                LocalDateTime.of(2026, 11, 11, 9, 0, 0), null, 0L, TransactionStatus.ACTIVE);

        IOException ex = assertThrows(IOException.class, () -> store.save(List.of(dupActive, dupActive2)));
        assertTrue(ex.getMessage().contains("baris 3"), ex.getMessage());
        assertEquals(before, Files.readString(csv));
        assertFalse(Files.exists(csv.resolveSibling("transactions.csv.tmp")));
    }

    @Test
    void saveNullThrowsIOException() {
        assertThrows(IOException.class, () -> store.save(null));
    }

    @Test
    void saveFailureKeepsOriginalAndCleansTmp() throws IOException {
        // Target berupa direktori tidak kosong -> move gagal; tmp harus dibersihkan.
        Files.createDirectories(csv);
        Files.writeString(csv.resolve("x.txt"), "x");

        assertThrows(IOException.class, () -> store.save(List.of(active())));

        assertTrue(Files.isDirectory(csv), "target asli tidak berubah");
        assertTrue(Files.exists(csv.resolve("x.txt")));
        assertFalse(Files.exists(csv.resolveSibling("transactions.csv.tmp")));
    }

    @Test
    void saveEmptyListWritesHeaderOnly() throws IOException {
        store.save(List.of());
        assertEquals(H + "\n", Files.readString(csv));
        assertTrue(store.load().isEmpty());
    }

    @Test
    void nullPathRejected() {
        assertThrows(IllegalArgumentException.class, () -> new FileDataStore(null));
    }
}

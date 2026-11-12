package com.parkease.service;

import com.parkease.model.Transaction;
import com.parkease.model.TransactionStatus;
import com.parkease.model.VehicleType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class HistoryServiceTest {

    private static final LocalDateTime BASE = LocalDateTime.of(2026, 11, 10, 8, 0, 0);

    private Transaction t1; // MOBIL AD1234AB DONE   08:00
    private Transaction t2; // MOTOR B777XYZ  ACTIVE 09:30
    private Transaction t3; // TRUK  L55TR    DONE   07:00
    private Transaction t4; // MOBIL AD99     ACTIVE 11:00
    private List<Transaction> source;
    private HistoryService service;

    @BeforeEach
    void setUp() {
        t1 = done("TRX-00001", "AD1234AB", VehicleType.MOBIL, "C-01", BASE, BASE.plusHours(2));
        t2 = active("TRX-00002", "B777XYZ", VehicleType.MOTOR, "M-03", BASE.plusMinutes(90));
        t3 = done("TRX-00003", "L55TR", VehicleType.TRUK, "T-01", BASE.minusHours(1), BASE.plusMinutes(30));
        t4 = active("TRX-00004", "AD99", VehicleType.MOBIL, "C-02", BASE.plusHours(3));
        source = new ArrayList<>(List.of(t1, t2, t3, t4));
        service = new HistoryService(() -> source);
    }

    private static Transaction done(String id, String plate, VehicleType type, String slot,
                                    LocalDateTime in, LocalDateTime out) {
        return new Transaction(id, plate, type, slot, in, out, 5000L, TransactionStatus.DONE);
    }

    private static Transaction active(String id, String plate, VehicleType type, String slot, LocalDateTime in) {
        return new Transaction(id, plate, type, slot, in, null, 0L, TransactionStatus.ACTIVE);
    }

    private static List<String> ids(List<Transaction> list) {
        return list.stream().map(Transaction::getId).toList();
    }

    @Test
    void noFilterReturnsAllNewestEntryFirst() {
        assertEquals(List.of("TRX-00004", "TRX-00002", "TRX-00001", "TRX-00003"),
                ids(service.search(null, null, null)));
    }

    @Test
    void blankKeywordMeansNoPlateFilter() {
        assertEquals(4, service.search("   ", null, null).size());
        assertEquals(4, service.search("", null, null).size());
    }

    @Test
    void keywordMatchesSubstringCaseInsensitive() {
        assertEquals(List.of("TRX-00004", "TRX-00001"), ids(service.search("ad", null, null)));
        assertEquals(List.of("TRX-00002"), ids(service.search("777x", null, null)));
    }

    @Test
    void keywordIgnoresWhitespace() {
        assertEquals(List.of("TRX-00001"), ids(service.search(" ad 12 34 ", null, null)));
    }

    @Test
    void filterByType() {
        assertEquals(List.of("TRX-00004", "TRX-00001"), ids(service.search(null, VehicleType.MOBIL, null)));
        assertEquals(List.of("TRX-00003"), ids(service.search(null, VehicleType.TRUK, null)));
    }

    @Test
    void filterByStatus() {
        assertEquals(List.of("TRX-00004", "TRX-00002"),
                ids(service.search(null, null, TransactionStatus.ACTIVE)));
        assertEquals(List.of("TRX-00001", "TRX-00003"),
                ids(service.search(null, null, TransactionStatus.DONE)));
    }

    @Test
    void combinedFilters() {
        assertEquals(List.of("TRX-00004"),
                ids(service.search("AD", VehicleType.MOBIL, TransactionStatus.ACTIVE)));
        assertTrue(service.search("AD", VehicleType.MOTOR, null).isEmpty());
    }

    @Test
    void noMatchReturnsEmptyList() {
        assertTrue(service.search("ZZZ", null, null).isEmpty());
    }

    @Test
    void sameEntryTimeOrderedByIdDescending() {
        Transaction a = done("TRX-00010", "A1", VehicleType.MOTOR, "M-01", BASE, BASE.plusHours(1));
        Transaction b = done("TRX-00011", "A2", VehicleType.MOTOR, "M-02", BASE, BASE.plusHours(1));
        HistoryService s = new HistoryService(() -> List.of(a, b));
        assertEquals(List.of("TRX-00011", "TRX-00010"), ids(s.search(null, null, null)));
    }

    @Test
    void supplierIsCalledOnEverySearchWithoutCache() {
        AtomicInteger calls = new AtomicInteger();
        HistoryService s = new HistoryService(() -> {
            calls.incrementAndGet();
            return source;
        });

        assertEquals(4, s.search(null, null, null).size());
        source.add(done("TRX-00005", "N1", VehicleType.MOTOR, "M-05", BASE.plusHours(4), BASE.plusHours(5)));
        assertEquals(5, s.search(null, null, null).size(), "data baru harus langsung terlihat");
        assertEquals(2, calls.get());
    }

    @Test
    void resultIsACopyAndDoesNotReorderSource() {
        List<Transaction> before = new ArrayList<>(source);
        List<Transaction> result = service.search(null, null, null);

        assertEquals(before, source, "urutan sumber tidak boleh berubah");
        result.clear();
        assertEquals(4, source.size(), "hasil tidak terhubung ke sumber");
    }

    @Test
    void nullSupplierResultTreatedAsEmpty() {
        HistoryService s = new HistoryService(() -> null);
        assertTrue(s.search(null, null, null).isEmpty());
    }

    @Test
    void nullSupplierRejected() {
        assertThrows(IllegalArgumentException.class, () -> new HistoryService(null));
    }
}

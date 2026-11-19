package com.parkease.service;

import com.parkease.model.Transaction;
import com.parkease.model.TransactionStatus;
import com.parkease.model.VehicleType;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class LiveEntryTest {

    private static final LocalDateTime ENTRY = LocalDateTime.of(2026, 11, 10, 9, 30, 0);
    private static final Transaction TX = new Transaction("TRX-00002", "B777XYZ", VehicleType.MOTOR,
            "M-03", ENTRY, null, 0L, TransactionStatus.ACTIVE);

    @Test
    void exposesTransactionFieldsAndDuration() {
        LiveEntry e = new LiveEntry(TX, Duration.ofMinutes(45));

        assertSame(TX, e.getTransaction());
        assertEquals("B777XYZ", e.getPlate());
        assertEquals(VehicleType.MOTOR, e.getType());
        assertEquals("M-03", e.getSlotCode());
        assertEquals(ENTRY, e.getEntryTime());
        assertEquals(Duration.ofMinutes(45), e.getDuration());
    }

    @Test
    void zeroDurationAllowed() {
        assertEquals(Duration.ZERO, new LiveEntry(TX, Duration.ZERO).getDuration());
    }

    @Test
    void rejectsNullTransaction() {
        assertThrows(IllegalArgumentException.class, () -> new LiveEntry(null, Duration.ZERO));
    }

    @Test
    void rejectsNullOrNegativeDuration() {
        assertThrows(IllegalArgumentException.class, () -> new LiveEntry(TX, null));
        assertThrows(IllegalArgumentException.class, () -> new LiveEntry(TX, Duration.ofSeconds(-1)));
    }
}

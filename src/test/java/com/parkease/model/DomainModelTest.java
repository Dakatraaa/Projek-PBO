package com.parkease.model;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/** Pengujian invariant model dan kontrak polimorfik Hari 0. */
class DomainModelTest {

    @Test
    void factoryCreatesCorrectSubclassWithoutDuplicatingTariffs() {
        Vehicle motor = VehicleFactory.create(VehicleType.MOTOR, "AD1234AB");
        Vehicle car = VehicleFactory.create(VehicleType.MOBIL, "B777XYZ");
        Vehicle truck = VehicleFactory.create(VehicleType.TRUK, "D42AA");

        assertInstanceOf(MotorVehicle.class, motor);
        assertInstanceOf(CarVehicle.class, car);
        assertInstanceOf(TruckVehicle.class, truck);
        assertEquals(VehicleType.MOTOR, motor.getType());
        assertEquals(2000L, motor.getType().getFirstHourRate());
        assertEquals(3000L, car.getType().getHourlyRate());
        assertEquals(5, truck.getType().getCapacity());
        assertThrows(IllegalArgumentException.class, () -> new MotorVehicle(" "));
    }

    @Test
    void slotSnapshotCannotChangeAfterConstruction() {
        ParkingSlot empty = new ParkingSlot("M-01", VehicleType.MOTOR);
        ParkingSlot occupied = new ParkingSlot("M-01", VehicleType.MOTOR, "AD1234AB");

        assertFalse(empty.isOccupied());
        assertTrue(occupied.isOccupied());
        assertNull(empty.getPlate());
        assertEquals("AD1234AB", occupied.getPlate());
        assertThrows(IllegalArgumentException.class,
                () -> new ParkingSlot("M-02", VehicleType.MOTOR, " "));
    }

    @Test
    void completingTransactionCreatesNewDoneSnapshot() {
        LocalDateTime entry = LocalDateTime.of(2026, 11, 10, 8, 0);
        Transaction active = Transaction.createActive("TRX-00001", "AD1234AB",
                VehicleType.MOBIL, "C-01", entry);
        Transaction done = active.complete(entry.plusMinutes(130), 11000L);

        assertEquals(TransactionStatus.ACTIVE, active.getStatus());
        assertNull(active.getExitTime());
        assertEquals(0L, active.getFee());
        assertEquals(TransactionStatus.DONE, done.getStatus());
        assertEquals(11000L, done.getFee());
        assertEquals(Duration.ofMinutes(130), done.getDuration(entry.plusDays(1)));
        assertEquals("TRX-00001", done.getId());
        assertThrows(IllegalStateException.class,
                () -> done.complete(entry.plusHours(3), 14000L));
    }

    @Test
    void transactionConstructorRejectsInvalidStatusAndTime() {
        LocalDateTime entry = LocalDateTime.of(2026, 11, 10, 8, 0);
        assertThrows(IllegalArgumentException.class, () -> new Transaction("TRX-00001",
                "AD1234AB", VehicleType.MOBIL, "C-01", entry, entry, 5000L,
                TransactionStatus.ACTIVE));
        assertThrows(NullPointerException.class, () -> new Transaction("TRX-00001",
                "AD1234AB", VehicleType.MOBIL, "C-01", entry, null, 0L,
                TransactionStatus.DONE));
        assertThrows(IllegalArgumentException.class, () -> new Transaction("TRX-00001",
                "AD1234AB", VehicleType.MOBIL, "C-01", entry, entry.minusSeconds(1), 5000L,
                TransactionStatus.DONE));
    }
}

package com.parkease.service;

import com.parkease.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Unit Test DefaultSlotAllocator")
class DefaultSlotAllocatorTest {

    private SlotAllocator allocator;

    @BeforeEach
    void setUp() {
        allocator = new DefaultSlotAllocator();
    }

    @Test
    @DisplayName("Total slot awal harus 30 dengan urutan Motor (10), Mobil (15), Truk (5)")
    void testTotalSlotsAndOrder() {
        assertEquals(30, allocator.total());
        assertEquals(30, allocator.free());
        assertEquals(0, allocator.used());

        List<ParkingSlot> slots = allocator.getAllSlots();
        assertEquals(30, slots.size());

        // Verifikasi kode slot awal dan akhir per jenis
        assertEquals("M-01", slots.get(0).getCode());
        assertEquals("M-10", slots.get(9).getCode());
        assertEquals("C-01", slots.get(10).getCode());
        assertEquals("C-15", slots.get(24).getCode());
        assertEquals("T-01", slots.get(25).getCode());
        assertEquals("T-05", slots.get(29).getCode());
    }

    @Test
    @DisplayName("Alokasi selalu memprioritaskan slot kosong dengan nomor terkecil")
    void testAllocateSmallestAvailableSlot() throws ParkingException {
        Vehicle car1 = new CarVehicle("B1111CAR");
        Vehicle car2 = new CarVehicle("B2222CAR");
        Vehicle car3 = new CarVehicle("B3333CAR");

        ParkingSlot slot1 = allocator.allocate(car1);
        assertEquals("C-01", slot1.getCode());

        ParkingSlot slot2 = allocator.allocate(car2);
        assertEquals("C-02", slot2.getCode());

        ParkingSlot slot3 = allocator.allocate(car3);
        assertEquals("C-03", slot3.getCode());

        // Lepaskan C-01, lalu kendaraan baru masuk harus mendapatkan kembali C-01
        allocator.release("C-01");
        Vehicle car4 = new CarVehicle("B4444CAR");
        ParkingSlot slotNew = allocator.allocate(car4);
        assertEquals("C-01", slotNew.getCode());
    }

    @Test
    void selectedSlotCanSkipEarlierSlotsAndRejectWrongOrOccupiedSlot() throws Exception {
        ParkingSlot chosen = allocator.allocate(new MotorVehicle("AD1234AB"), "M-04");
        assertEquals("M-04", chosen.getCode());
        assertFalse(allocator.getAllSlots().get(0).isOccupied());
        assertEquals("Slot parkir M-04 sudah terisi", assertThrows(ParkingException.class,
                () -> allocator.allocate(new MotorVehicle("AD2222AB"), "M-04")).getMessage());
        assertEquals("Slot parkir tidak sesuai jenis kendaraan", assertThrows(ParkingException.class,
                () -> allocator.allocate(new MotorVehicle("AD3333AB"), "C-01")).getMessage());
        assertEquals(1, allocator.used());
    }

    @Test
    @DisplayName("Kapasitas penuh Motor (10) melempar ParkingException 'Slot untuk Motor sudah penuh'")
    void testMotorCapacityFullThrowsException() throws ParkingException {
        for (int i = 1; i <= 10; i++) {
            allocator.allocate(new MotorVehicle("AD" + i + "AA"));
        }
        assertEquals(10, allocator.used());

        ParkingException ex = assertThrows(ParkingException.class, 
                () -> allocator.allocate(new MotorVehicle("AD9999EX")));
        assertEquals("Slot untuk Motor sudah penuh", ex.getMessage());
    }

    @Test
    @DisplayName("Kapasitas penuh Truk (5) melempar ParkingException 'Slot untuk Truk sudah penuh'")
    void testTruckCapacityFullThrowsException() throws ParkingException {
        for (int i = 1; i <= 5; i++) {
            allocator.allocate(new TruckVehicle("T" + i + "TRK"));
        }

        ParkingException ex = assertThrows(ParkingException.class, 
                () -> allocator.allocate(new TruckVehicle("T9999EX")));
        assertEquals("Slot untuk Truk sudah penuh", ex.getMessage());
    }

    @Test
    @DisplayName("Plat yang masih aktif parkir ditolak dengan pesan konsisten PRD")
    void testDuplicateActivePlateThrowsException() throws ParkingException {
        Vehicle car = new CarVehicle("AD1234AB");
        allocator.allocate(car);

        ParkingException ex = assertThrows(ParkingException.class, 
                () -> allocator.allocate(new CarVehicle("AD1234AB")));
        assertEquals("Kendaraan dengan nomor polisi AD1234AB masih parkir", ex.getMessage());
    }

    @Test
    @DisplayName("Operasi restore dan release slot memulihkan status okupansi dengan benar")
    void testRestoreAndRelease() {
        allocator.restore("M-03", "AD7777XX");
        assertEquals(1, allocator.used());
        assertEquals(29, allocator.free());

        List<ParkingSlot> slots = allocator.getAllSlots();
        ParkingSlot m03 = slots.stream().filter(s -> s.getCode().equals("M-03")).findFirst().orElseThrow();
        assertTrue(m03.isOccupied());
        assertEquals("AD7777XX", m03.getPlate());

        allocator.release("M-03");
        assertEquals(0, allocator.used());
        assertEquals(30, allocator.free());
    }

    @Test
    @DisplayName("getAllSlots() mengembalikan List unmodifiable (immutable defensive copy)")
    void testImmutableSnapshotDefensiveCopy() throws ParkingException {
        List<ParkingSlot> slots = allocator.getAllSlots();
        assertThrows(UnsupportedOperationException.class, slots::clear);

        ParkingSlot slot = slots.get(0);
        assertFalse(slot.isOccupied());

        // Alokasi tidak memutasikan objek lama (karena ParkingSlot immutable)
        allocator.allocate(new MotorVehicle("M1111MOT"));
        assertFalse(slot.isOccupied()); // Referensi objek snapshot lama tidak berubah
    }

    @Test
    @DisplayName("Validasi argumen ilegal pada release dan restore")
    void testInvalidArgumentsValidation() {
        assertThrows(IllegalArgumentException.class, () -> allocator.release(null));
        assertThrows(IllegalArgumentException.class, () -> allocator.release("INVALID-CODE"));

        assertThrows(IllegalArgumentException.class, () -> allocator.restore(null, "AD1234"));
        assertThrows(IllegalArgumentException.class, () -> allocator.restore("M-01", null));
        assertThrows(IllegalArgumentException.class, () -> allocator.restore("M-01", "   "));

        // Restore plat yang sudah ada di slot lain harus melempar IllegalStateException
        allocator.restore("M-01", "AD1234AB");
        assertThrows(IllegalStateException.class, () -> allocator.restore("M-02", "AD1234AB"));
    }
}


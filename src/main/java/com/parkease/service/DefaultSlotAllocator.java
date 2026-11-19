package com.parkease.service;

import com.parkease.model.ParkingException;
import com.parkease.model.ParkingSlot;
import com.parkease.model.Vehicle;
import com.parkease.model.VehicleType;

import java.util.*;

/**
 * Implementasi standar SlotAllocator sesuai PRD Bagian 3, 5.2, dan 6.2.
 * 
 * Aturan Bisnis & Spesifikasi:
 * - 30 slot total: 10 Motor (M-01..M-10), 15 Mobil (C-01..C-15), 5 Truk (T-01..T-05).
 * - Slot bersifat eksklusif untuk jenisnya.
 * - Pemilihan slot eksplisit digunakan oleh GUI/CLI; alokasi lama tetap tersedia.
 * - Slot bersifat immutable; mutasi state dilakukan dengan mengganti snapshot objek baru.
 * - getAllSlots() mengembalikan List.copyOf yang tidak dapat dimodifikasi.
 * - Dilengkapi Java assertion (assert used() + free() == total()) untuk validasi invariant internal (-ea).
 */
public class DefaultSlotAllocator implements SlotAllocator {

    private final Map<String, ParkingSlot> slots = new LinkedHashMap<>();

    public DefaultSlotAllocator() {
        initSlots();
        checkInvariant();
    }

    private void initSlots() {
        for (VehicleType type : VehicleType.values()) {
            for (int i = 1; i <= type.getCapacity(); i++) {
                String code = String.format("%s-%02d", type.getSlotPrefix(), i);
                slots.put(code, new ParkingSlot(code, type, null));
            }
        }
    }

    private void checkInvariant() {
        assert used() + free() == total() : 
            String.format("Invariant violated: used(%d) + free(%d) != total(%d)", used(), free(), total());
    }

    /** Alokasi otomatis lama untuk pemanggil yang belum memilih slot. */
    @Override
    public synchronized ParkingSlot allocate(Vehicle vehicle) throws ParkingException {
        Objects.requireNonNull(vehicle, "Vehicle tidak boleh null");
        rejectDuplicatePlate(vehicle.getPlate());
        for (ParkingSlot slot : slots.values()) {
            if (slot.getType() == vehicle.getType() && !slot.isOccupied()) {
                return allocate(vehicle, slot.getCode());
            }
        }
        throw new ParkingException("Slot untuk " + vehicle.getType().getLabel() + " sudah penuh");
    }

    /** Menempati slot yang dipilih operator secara atomik. */
    @Override
    public synchronized ParkingSlot allocate(Vehicle vehicle, String slotCode) throws ParkingException {
        Objects.requireNonNull(vehicle, "Vehicle tidak boleh null");
        String plate = vehicle.getPlate();

        rejectDuplicatePlate(plate);

        ParkingSlot targetSlot = slots.get(slotCode);
        if (targetSlot == null || targetSlot.getType() != vehicle.getType()) {
            throw new ParkingException("Slot parkir tidak sesuai jenis kendaraan");
        }
        if (targetSlot.isOccupied()) {
            throw new ParkingException("Slot parkir " + slotCode + " sudah terisi");
        }

        // Buat snapshot baru immutable
        ParkingSlot occupiedSlot = new ParkingSlot(targetSlot.getCode(), targetSlot.getType(), plate);
        slots.put(targetSlot.getCode(), occupiedSlot);

        checkInvariant();
        return occupiedSlot;
    }

    private void rejectDuplicatePlate(String plate) throws ParkingException {
        for (ParkingSlot slot : slots.values()) {
            if (slot.isOccupied() && slot.getPlate().equalsIgnoreCase(plate)) {
                throw new ParkingException("Kendaraan dengan nomor polisi " + plate + " masih parkir");
            }
        }
    }

    @Override
    public synchronized void release(String slotCode) {
        if (slotCode == null || !slots.containsKey(slotCode)) {
            throw new IllegalArgumentException("Kode slot tidak valid: " + slotCode);
        }

        ParkingSlot current = slots.get(slotCode);
        if (current.isOccupied()) {
            ParkingSlot releasedSlot = new ParkingSlot(current.getCode(), current.getType(), null);
            slots.put(slotCode, releasedSlot);
        }

        checkInvariant();
    }

    @Override
    public synchronized void restore(String slotCode, String plate) {
        if (slotCode == null || !slots.containsKey(slotCode)) {
            throw new IllegalArgumentException("Kode slot tidak valid: " + slotCode);
        }
        if (plate == null || plate.isBlank()) {
            throw new IllegalArgumentException("Plat tidak boleh null atau kosong untuk restore slot");
        }

        // Pastikan plat tidak terduplikasi di slot lain
        for (Map.Entry<String, ParkingSlot> entry : slots.entrySet()) {
            if (!entry.getKey().equals(slotCode) && entry.getValue().isOccupied() &&
                    entry.getValue().getPlate().equalsIgnoreCase(plate)) {
                throw new IllegalStateException("Plat sudah dialokasikan di slot lain: " + entry.getKey());
            }
        }

        ParkingSlot current = slots.get(slotCode);
        ParkingSlot restoredSlot = new ParkingSlot(current.getCode(), current.getType(), plate.trim());
        slots.put(slotCode, restoredSlot);

        checkInvariant();
    }

    @Override
    public synchronized List<ParkingSlot> getAllSlots() {
        return List.copyOf(slots.values());
    }

    @Override
    public synchronized int total() {
        return slots.size();
    }

    @Override
    public synchronized int free() {
        int count = 0;
        for (ParkingSlot slot : slots.values()) {
            if (!slot.isOccupied()) {
                count++;
            }
        }
        return count;
    }

    @Override
    public synchronized int used() {
        int count = 0;
        for (ParkingSlot slot : slots.values()) {
            if (slot.isOccupied()) {
                count++;
            }
        }
        return count;
    }
}


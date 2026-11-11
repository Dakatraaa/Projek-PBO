package com.parkease.service;

import com.parkease.model.ParkingException;
import com.parkease.model.ParkingSlot;
import com.parkease.model.Vehicle;
import java.util.List;

/**
 * Kontrak manajemen dan alokasi slot parkir (PRD Bagian 6.2).
 */
public interface SlotAllocator {
    ParkingSlot allocate(Vehicle vehicle) throws ParkingException;
    void release(String slotCode);
    void restore(String slotCode, String plate);
    List<ParkingSlot> getAllSlots();
    int total();
    int free();
    int used();
}


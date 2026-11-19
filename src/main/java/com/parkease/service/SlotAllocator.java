package com.parkease.service;

import com.parkease.model.ParkingException;
import com.parkease.model.ParkingSlot;
import com.parkease.model.Vehicle;
import java.util.List;

/**
 * Kontrak manajemen dan alokasi slot parkir (PRD Bagian 6.2).
 */
public interface SlotAllocator {
    /** Memilih slot kosong bernomor terkecil sesuai jenis kendaraan. */
    ParkingSlot allocate(Vehicle vehicle) throws ParkingException;
    /** Menempati slot pilihan jika sesuai jenis kendaraan dan masih kosong. */
    default ParkingSlot allocate(Vehicle vehicle, String slotCode) throws ParkingException {
        throw new ParkingException("Pemilihan slot tidak didukung");
    }
    /** Melepas slot setelah checkout berhasil. */
    void release(String slotCode);
    /** Memulihkan okupansi slot dari transaksi ACTIVE saat startup. */
    void restore(String slotCode, String plate);
    /** Mengembalikan daftar snapshot slot yang tidak dapat diubah. */
    List<ParkingSlot> getAllSlots();
    /** Mengembalikan seluruh kapasitas slot. */
    int total();
    /** Mengembalikan jumlah slot kosong. */
    int free();
    /** Mengembalikan jumlah slot terisi. */
    int used();
}


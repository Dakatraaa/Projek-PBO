package com.parkease.model;

/**
 * Representasi tipe kendaraan beserta konfigurasi tarif, prefix slot, dan kapasitas.
 * Didefinisikan sebagai SATU sumber konfigurasi tarif (PRD Bagian 5.1 & 6.1).
 */
public enum VehicleType {
    MOTOR("Motor", 2000, 1000, "M", 10),
    MOBIL("Mobil", 5000, 3000, "C", 15),
    TRUK("Truk", 8000, 5000, "T", 5);

    private final String label;
    private final long firstHourRate;
    private final long hourlyRate;
    private final String slotPrefix;
    private final int capacity;

    VehicleType(String label, long firstHourRate, long hourlyRate, String slotPrefix, int capacity) {
        this.label = label;
        this.firstHourRate = firstHourRate;
        this.hourlyRate = hourlyRate;
        this.slotPrefix = slotPrefix;
        this.capacity = capacity;
    }

    /** Mengembalikan label jenis untuk tampilan. */
    public String getLabel() {
        return label;
    }

    /** Mengembalikan tarif jam pertama dalam Rupiah. */
    public long getFirstHourRate() {
        return firstHourRate;
    }

    /** Mengembalikan tarif tiap jam berikutnya dalam Rupiah. */
    public long getHourlyRate() {
        return hourlyRate;
    }

    /** Mengembalikan awalan kode slot. */
    public String getSlotPrefix() {
        return slotPrefix;
    }

    /** Mengembalikan kapasitas slot khusus jenis ini. */
    public int getCapacity() {
        return capacity;
    }
}


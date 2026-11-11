package com.parkease.model;

/**
 * Checked exception untuk kegagalan aturan bisnis ParkEase (PRD Bagian 6.1).
 */
public class ParkingException extends Exception {
    /** Membuat kegagalan aturan bisnis dengan pesan untuk pengguna. */
    public ParkingException(String message) {
        super(message);
    }

    /** Membuat kegagalan aturan bisnis dengan penyebab teknis. */
    public ParkingException(String message, Throwable cause) {
        super(message, cause);
    }
}


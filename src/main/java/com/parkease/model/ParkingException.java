package com.parkease.model;

/**
 * Checked exception untuk kegagalan aturan bisnis ParkEase (PRD Bagian 6.1).
 */
public class ParkingException extends Exception {
    public ParkingException(String message) {
        super(message);
    }

    public ParkingException(String message, Throwable cause) {
        super(message, cause);
    }
}


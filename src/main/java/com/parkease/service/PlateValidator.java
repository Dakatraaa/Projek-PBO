package com.parkease.service;

import com.parkease.model.ParkingException;

// validasi dan normalisasi plat nomor polisi
public interface PlateValidator {
    String normalizeAndValidate(String raw) throws ParkingException;
}
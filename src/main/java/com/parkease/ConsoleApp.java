package com.parkease;

import com.parkease.model.ParkingException;
import com.parkease.model.ParkingSlot;
import com.parkease.model.Transaction;
import com.parkease.model.VehicleType;
import com.parkease.service.ParkingService;
import com.parkease.service.StatisticsService;
import com.parkease.util.Formatter;

import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.Scanner;

/** Antarmuka konsol untuk menguji alur parkir melalui layanan yang sama dengan GUI. */
public final class ConsoleApp {
    private final ParkingService parking;
    private final StatisticsService statistics;
    private final Scanner input;
    private final PrintStream output;
    private boolean running;

    /** Membuat aplikasi konsol dengan sumber input dan output yang dapat diganti saat tes. */
    public ConsoleApp(ParkingService parking, StatisticsService statistics,
                      InputStream input, PrintStream output) {
        this.parking = Objects.requireNonNull(parking, "ParkingService tidak boleh null");
        this.statistics = Objects.requireNonNull(statistics, "StatisticsService tidak boleh null");
        this.input = new Scanner(Objects.requireNonNull(input, "Input tidak boleh null"), StandardCharsets.UTF_8);
        this.output = Objects.requireNonNull(output, "Output tidak boleh null");
    }

    /** Menjalankan menu sampai pengguna memilih keluar atau input berakhir. */
    public void run() {
        running = true;
        while (running) {
            output.println("\n=== ParkEase ===");
            output.println("1. Kendaraan masuk");
            output.println("2. Kendaraan keluar");
            output.println("3. Slot parkir");
            output.println("4. Riwayat transaksi");
            output.println("5. Statistik");
            output.println("0. Keluar");
            String choice = readLine("Pilih menu: ");
            if (choice == null) {
                break;
            }
            try {
                switch (choice.trim()) {
                    case "1" -> checkIn();
                    case "2" -> checkOut();
                    case "3" -> showSlots();
                    case "4" -> showHistory();
                    case "5" -> showStatistics();
                    case "0" -> running = false;
                    default -> output.println("Menu tidak dikenal");
                }
            } catch (ParkingException error) {
                output.println("Gagal: " + error.getMessage());
            }
        }
        output.println("Sampai jumpa.");
    }

    private void checkIn() throws ParkingException {
        String plate = readLine("Nomor polisi: ");
        if (plate == null) return;
        output.println("Jenis: 1. Motor  2. Mobil  3. Truk");
        String choice = readLine("Pilih jenis: ");
        if (choice == null) return;
        VehicleType type = switch (choice.trim()) {
            case "1" -> VehicleType.MOTOR;
            case "2" -> VehicleType.MOBIL;
            case "3" -> VehicleType.TRUK;
            default -> null;
        };
        if (type == null) {
            output.println("Jenis kendaraan tidak dikenal");
            return;
        }
        output.println("Slot kosong untuk " + type.getLabel() + ":");
        boolean available = false;
        for (ParkingSlot slot : parking.getAllSlots()) {
            if (slot.getType() == type && !slot.isOccupied()) {
                output.println("- " + slot.getCode());
                available = true;
            }
        }
        if (!available) {
            output.println("Gagal: Slot untuk " + type.getLabel() + " sudah penuh");
            return;
        }
        String slotCode = readLine("Pilih kode slot: ");
        if (slotCode == null) return;
        Transaction transaction = parking.checkIn(plate, type, slotCode.trim().toUpperCase(java.util.Locale.ROOT));
        output.printf("Masuk berhasil: %s | %s | %s | %s%n",
                transaction.getId(), transaction.getPlate(), transaction.getType().getLabel(),
                transaction.getSlotCode());
    }

    private void checkOut() throws ParkingException {
        String plate = readLine("Nomor polisi: ");
        if (plate == null) return;
        Transaction preview = parking.previewCheckOut(plate);
        output.printf("Pratinjau: %s | %s | %s%n", preview.getPlate(),
                preview.getSlotCode(), Formatter.formatRupiah(preview.getFee()));
        String answer = readLine("Konfirmasi keluar? (y/N): ");
        if (answer == null || !answer.trim().equalsIgnoreCase("y")) {
            output.println("Keluar dibatalkan");
            return;
        }
        Transaction completed = parking.checkOut(plate, preview.getFee());
        output.printf("Keluar berhasil: %s | %s%n", completed.getId(),
                Formatter.formatRupiah(completed.getFee()));
    }

    private void showSlots() {
        output.println("Slot parkir:");
        for (ParkingSlot slot : parking.getAllSlots()) {
            output.printf("%s | %s | %s%n", slot.getCode(), slot.getType().getLabel(),
                    slot.isOccupied() ? slot.getPlate() : "Kosong");
        }
    }

    private void showHistory() {
        output.println("Riwayat transaksi:");
        for (Transaction transaction : parking.getHistory()) {
            output.printf("%s | %s | %s | %s | %s | %s%n",
                    transaction.getId(), transaction.getPlate(), transaction.getType().getLabel(),
                    transaction.getSlotCode(), transaction.getStatus(),
                    Formatter.formatRupiah(transaction.getFee()));
        }
    }

    private void showStatistics() {
        Map<VehicleType, Integer> counts = statistics.countByType();
        output.printf("Slot: total %d | terisi %d | kosong %d%n",
                statistics.totalSlots(), statistics.usedSlots(), statistics.freeSlots());
        output.printf("Selesai: %d | pendapatan %s | rata-rata durasi %d menit%n",
                statistics.completedCount(), Formatter.formatRupiah(statistics.totalRevenue()),
                statistics.averageDurationMinutes());
        for (VehicleType type : VehicleType.values()) {
            output.printf("%s: %d transaksi%n", type.getLabel(),
                    counts.get(type));
        }
    }

    private String readLine(String prompt) {
        output.print(prompt);
        output.flush();
        if (!input.hasNextLine()) {
            running = false;
            return null;
        }
        return input.nextLine();
    }
}

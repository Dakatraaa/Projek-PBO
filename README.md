# ParkEase

ParkEase adalah sistem manajemen parkir desktop untuk satu lokasi dan satu operator, berdasarkan [PRD v2.0](docs/PRD%20ParkEase%20FInal.pdf). Proyek memakai Java 17, Swing, Maven, JUnit 5, dan penyimpanan CSV lokal.

## Perubahan aturan slot setelah PRD v2.0

Saat check-in melalui GUI atau konsol, operator memilih slot kosong sesuai jenis kendaraan.
Pilihan diperiksa kembali di `ParkingService` dan `SlotAllocator` saat transaksi diproses;
slot yang sudah terisi atau salah jenis ditolak tanpa menyimpan transaksi.
Method `allocate(Vehicle)` dan `checkIn(String, VehicleType)` tetap tersedia untuk
kompatibilitas kode lama, tetapi alur pengguna memakai overload dengan kode slot.

## Status

Branch integrasi memuat modul A1, A2, dan A3. Enam halaman GUI, konsol, dan penyimpanan CSV telah terhubung melalui `Main`. Uji manual GUI dan dokumen pengumpulan akhir masih perlu ditinjau tim.

## Struktur

```text
docs/                         PRD v2.0
src/main/java/com/parkease/
  model/                      model domain immutable dan hierarki Vehicle
  service/                    kontrak layanan dan implementasi sesuai owner
  storage/                    kontrak serta implementasi CSV oleh A3
  ui/                         panel Swing sesuai owner
  util/                       utilitas format oleh A2
src/test/java/com/parkease/   tes JUnit 5
```

## Build

Pasang JDK 17 dan Apache Maven 3.9+, lalu jalankan:

```sh
mvn clean test
mvn package
```

`pom.xml` memakai `--release 17`, JUnit 5 hanya untuk tes, dan manifest JAR menunjuk ke `com.parkease.Main`. Jalankan GUI dengan `java -jar target/parkease-1.0.jar`, atau konsol dengan `java -jar target/parkease-1.0.jar --console`.

## Pembagian file

- **A1:** `pom.xml`, `.gitignore`, model, interface bersama, `ParkingService`, `Main`, `ConsoleApp`, `MainFrame`, `DashboardPanel`, dan tes miliknya.
- **A2:** `DefaultSlotAllocator`, `DefaultFeeCalculator`, `DefaultPlateValidator`, `StatisticsService`, `Formatter`, `UITheme`, `EntryPanel`, `SlotGridPanel`, `ExitPanel`, dan tes miliknya.
- **A3:** `FileDataStore`, `AppLock`, `HistoryService`, `LiveEntry`, `LiveDurationUpdater`, `HistoryPanel`, `ActiveVehiclesPanel`, dan tes miliknya.

Signature bersama mengikuti PRD Bagian 6. Perubahan kontrak perlu dibahas oleh ketiga anggota sebelum disatukan. README ini disiapkan A1 atas instruksi ketua; A3 dapat menyunting petunjuk operasional pada tahapnya.

## Data lokal

Data runtime disimpan di `data/transactions.csv` dan tidak dilacak Git. Jika aplikasi kelak menolak CSV yang rusak, tutup aplikasi, salin berkas rusak untuk pemeriksaan, pulihkan `data/transactions.csv.bak` bila valid, lalu jalankan kembali. Jangan membuka ulang aplikasi untuk menimpa CSV yang belum diperbaiki.

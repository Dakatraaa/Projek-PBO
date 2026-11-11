# A1 - Hasil Day 1

Target PRD v2.0 Bagian 11: ParkingService dasar + test; shell MainFrame.

## File selesai

- `src/main/java/com/parkease/service/ParkingService.java`: alur dasar yang sudah ada diuji; mutasi dan preview memerlukan `init()` sukses. `init()` ulang setelah sukses tidak memulihkan slot dua kali. Pembacaan snapshot slot memakai state lock service.
- `src/test/java/com/parkease/service/ParkingServiceTest.java`: 15 tes dengan fake DataStore, SlotAllocator, FeeCalculator, PlateValidator, serta MutableClock. Tes tidak bergantung pada implementasi A2/A3.
- `src/main/java/com/parkease/ui/MainFrame.java`: ukuran awal 1000 x 650, sidebar 200 px, enam halaman CardLayout dengan placeholder, styling dari UITheme A2, navigasi pada EDT, dan `setPage` untuk integrasi panel selanjutnya.

## Validasi

- JDK Temurin 17.0.21, Maven 3.9.9, JUnit 5; `mvn clean test`: **68 tes lulus, 0 gagal/error/skip**, termasuk 15 tes ParkingService.
- Kasus core: check-in, normalisasi melalui validator, duplikasi ACTIVE, slot penuh, rollback masuk/keluar, preview tanpa mutasi, konfirmasi biaya berubah, waktu mundur, restore ACTIVE, kelanjutan ID, snapshot immutable, dan pemblokiran mutasi setelah load gagal.
- Listener diperiksa setelah save, tepat sekali per sukses, di luar lock dengan pembacaan dari thread lain; exception callback tidak menghalangi listener berikutnya.
- Check-in plat sama dari dua thread menghasilkan satu transaksi sukses dan satu penolakan tanpa save ganda.
- Smoke check Swing pada EDT: enam tombol navigasi, judul halaman, satu kartu terlihat, serta penggantian panel tidak menambah jumlah kartu.
- `git diff --check` bersih. Tidak ada commit, push, atau merge.

Alasan OOP: ParkingService mengorkestrasi interface melalui dependency injection. VehicleFactory menghasilkan Vehicle polimorfik untuk allocator dan kalkulator. Fake dapat menggantikan dependency produksi tanpa mengubah kontrak. Transaksi dan slot tetap immutable.

## Menjalankan shell

Sesudah kompilasi:

```sh
java -cp target/classes com.parkease.ui.MainFrame
```

Shell hanya menampilkan navigasi dan placeholder, belum melakukan I/O atau transaksi. `Main` dan jalur JAR aplikasi penuh belum tersedia pada tahap ini.

Di lingkungan pengerjaan ini Maven/JDK 17 portable serta cache dependency tersedia di `out/` yang diabaikan Git. Build dapat diulang melalui PowerShell dari root repo:

```powershell
$env:JAVA_HOME = (Resolve-Path 'out/build-tools/jdk-17.0.21+9').Path
& 'out/build-tools/apache-maven-3.9.9/bin/mvn.cmd' '-Dmaven.repo.local=out/maven-repository' clean test
& "$env:JAVA_HOME/bin/java.exe" -cp target/classes com.parkease.ui.MainFrame
```

## Batas tahap dan target berikutnya

Tidak ada blocker untuk target A1 Day 1. File A2/A3 dan signature Bagian 6 tidak diubah. Asumsi implementasi: `init()` adalah operasi startup satu kali; percobaan ulang setelah sukses menjadi no-op, bukan reload runtime.

Day 2: ConsoleApp dan DashboardPanel; integrasi persistensi/lock produksi menunggu modul A3. Lifecycle Kendaraan Aktif dan pelepasan AppLock dipasang saat integrasi panel/updater, sebelum aplikasi penuh dirilis. Minta review A2/A3 sebelum integrasi sesuai PRD.

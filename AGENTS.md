# Aturan kerja ParkEase

- Baca `docs/PRD ParkEase FInal.pdf` sebelum mengubah kode. PRD v2.0 adalah acuan kontrak dan aturan bisnis.
- Gunakan Java 17 (`maven.compiler.release=17`), Maven, dan JUnit 5. Jalankan `mvn clean test` sebelum mengusulkan integrasi.
- Hormati owner file pada PRD Bagian 12. A1 mengerjakan model/kontrak/core dan GUI utama; A2 aturan parkir/statistik/UI terkait; A3 storage/riwayat/live/UI terkait.
- Jangan ubah signature pada PRD Bagian 6 tanpa membahas dampaknya dengan ketiga anggota. `checkOut(String,long)`, `allocate(Vehicle)`, dan `calculate(Vehicle,Duration)` adalah kontrak v2.0.
- Model `Transaction` dan `ParkingSlot` immutable. Gunakan `Clock` injection untuk waktu dan `long` untuk Rupiah. Jangan impor Swing ke model, service, storage, atau util.
- Mutasi transaksi melalui `ParkingService`; kegagalan save harus rollback dan listener hanya dipanggil setelah save berhasil, di luar state lock.
- CSV rusak harus menghentikan inisialisasi tanpa menimpa file. I/O GUI berjalan di background, pembaruan Swing di EDT.
- Jangan commit, push, atau merge tanpa instruksi ketua tim.

package com.parkease.storage;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Penjaga single instance berbasis file lock (PRD v2.0 bagian 7.2 poin 6).
 *
 * <p>Pemakaian di {@code Main}:
 * <pre>{@code
 * try (AppLock lock = new AppLock(Path.of("data", "parkease.lock"))) {
 *     if (!lock.tryAcquire()) {
 *         // tampilkan peringatan "aplikasi sudah berjalan", lalu keluar
 *         return;
 *     }
 *     // ... jalankan aplikasi
 * }
 * }</pre>
 *
 * <p>Lock dilepas oleh {@link #close()} dan otomatis oleh OS bila proses mati.
 * Berkas lock sengaja tidak dihapus saat close agar tidak terjadi balapan antar proses.
 * Lock ini tidak untuk berbagi CSV melalui jaringan.
 */
public final class AppLock implements AutoCloseable {

    private final Path lockFile;
    private FileChannel channel;
    private FileLock lock;

    /**
     * @param lockFile lokasi berkas lock, misalnya {@code data/parkease.lock}
     */
    public AppLock(Path lockFile) {
        if (lockFile == null) {
            throw new IllegalArgumentException("Path berkas lock wajib diisi");
        }
        this.lockFile = lockFile;
    }

    /**
     * Mencoba mengambil lock eksklusif tanpa menunggu.
     *
     * @return true jika lock berhasil dipegang (atau sudah dipegang objek ini);
     *         false jika instance lain sedang memegangnya
     * @throws IOException jika berkas lock tidak dapat dibuat atau dibuka
     */
    public synchronized boolean tryAcquire() throws IOException {
        if (isHeld()) {
            return true;
        }
        Path parent = lockFile.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        FileChannel ch = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        try {
            FileLock l = ch.tryLock();
            if (l == null) { // dipegang proses lain
                ch.close();
                return false;
            }
            channel = ch;
            lock = l;
            return true;
        } catch (OverlappingFileLockException e) { // dipegang objek lain di JVM yang sama
            ch.close();
            return false;
        } catch (IOException | RuntimeException e) {
            ch.close();
            throw e;
        }
    }

    /** @return true jika objek ini sedang memegang lock */
    public synchronized boolean isHeld() {
        return lock != null && lock.isValid();
    }

    /** Melepas lock. Aman dipanggil berulang kali. */
    @Override
    public synchronized void close() throws IOException {
        FileLock l = lock;
        FileChannel ch = channel;
        lock = null;
        channel = null;
        try {
            if (l != null && l.isValid()) {
                l.release();
            }
        } finally {
            if (ch != null) {
                ch.close();
            }
        }
    }
}

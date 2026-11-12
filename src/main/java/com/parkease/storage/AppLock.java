package com.parkease.storage;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

// supaya aplikasi cuma bisa dibuka satu kali
public final class AppLock implements AutoCloseable {

    private final Path lockFile;
    // channel dan lock dipakai untuk mengunci file
    private FileChannel channel;
    private FileLock lock;

    // constructor, belum langsung mengunci
    public AppLock(Path lockFile) {
        if (lockFile == null) {
            throw new IllegalArgumentException("Path berkas lock wajib diisi");
        }
        this.lockFile = lockFile;
    }

    // coba kunci file, true kalau berhasil, false kalau sudah dipakai aplikasi lain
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
            // sudah dipegang aplikasi lain
            if (l == null) {
                ch.close();
                return false;
            }
            channel = ch;
            lock = l;
            return true;
        } catch (OverlappingFileLockException e) {
            ch.close();
            return false;
        } catch (IOException | RuntimeException e) {
            ch.close();
            throw e;
        }
    }

    // cek apakah lock sedang dipegang
    public synchronized boolean isHeld() {
        return lock != null && lock.isValid();
    }

    // lepas lock, boleh dipanggil berkali-kali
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

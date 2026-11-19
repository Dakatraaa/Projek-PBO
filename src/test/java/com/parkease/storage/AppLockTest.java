package com.parkease.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class AppLockTest {

    @TempDir
    Path dir;

    @Test
    void firstInstanceAcquires() throws IOException {
        try (AppLock lock = new AppLock(dir.resolve("parkease.lock"))) {
            assertFalse(lock.isHeld());
            assertTrue(lock.tryAcquire());
            assertTrue(lock.isHeld());
        }
    }

    // dua lock ke file yang sama, yang kedua harus ditolak
    @Test
    void secondInstanceOnSameFileIsRejected() throws IOException {
        Path file = dir.resolve("parkease.lock");
        try (AppLock first = new AppLock(file); AppLock second = new AppLock(file)) {
            assertTrue(first.tryAcquire());
            assertFalse(second.tryAcquire());
            assertFalse(second.isHeld());
            assertTrue(first.isHeld(), "instance pertama tetap memegang lock");
        }
    }

    @Test
    void lockCanBeAcquiredAgainAfterClose() throws IOException {
        Path file = dir.resolve("parkease.lock");
        AppLock first = new AppLock(file);
        assertTrue(first.tryAcquire());
        first.close();
        assertFalse(first.isHeld());

        try (AppLock second = new AppLock(file)) {
            assertTrue(second.tryAcquire());
        }
    }

    @Test
    void tryAcquireTwiceOnSameObjectStaysTrue() throws IOException {
        try (AppLock lock = new AppLock(dir.resolve("parkease.lock"))) {
            assertTrue(lock.tryAcquire());
            assertTrue(lock.tryAcquire());
            assertTrue(lock.isHeld());
        }
    }

    @Test
    void closeIsIdempotent() throws IOException {
        AppLock lock = new AppLock(dir.resolve("parkease.lock"));
        assertTrue(lock.tryAcquire());
        lock.close();
        assertDoesNotThrow(lock::close);
    }

    @Test
    void closeWithoutAcquireIsSafe() {
        AppLock lock = new AppLock(dir.resolve("parkease.lock"));
        assertDoesNotThrow(lock::close);
    }

    @Test
    void createsParentFolder() throws IOException {
        Path file = dir.resolve("data").resolve("parkease.lock");
        assertFalse(Files.exists(file.getParent()));
        try (AppLock lock = new AppLock(file)) {
            assertTrue(lock.tryAcquire());
            assertTrue(Files.exists(file));
        }
    }

    @Test
    void lockFileIsKeptAfterClose() throws IOException {
        Path file = dir.resolve("parkease.lock");
        try (AppLock lock = new AppLock(file)) {
            assertTrue(lock.tryAcquire());
        }
        assertTrue(Files.exists(file));
    }

    @Test
    void differentFilesDoNotBlockEachOther() throws IOException {
        try (AppLock a = new AppLock(dir.resolve("a.lock")); AppLock b = new AppLock(dir.resolve("b.lock"))) {
            assertTrue(a.tryAcquire());
            assertTrue(b.tryAcquire());
        }
    }

    @Test
    void nullPathRejected() {
        assertThrows(IllegalArgumentException.class, () -> new AppLock(null));
    }
}

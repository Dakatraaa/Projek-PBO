@echo off
cd /d "%~dp0"
title ParkEase - Smart Parking Management System

REM Cek apakah file JAR executable sudah ada
if not exist "target\parkease-1.0.jar" (
    echo File executable parkease-1.0.jar belum ditemukan.
    echo Sedang melakukan packaging aplikasi via Maven...
    call mvn clean package -DskipTests
    echo.
)

REM Jalankan aplikasi dari file JAR executable
java -jar "target\parkease-1.0.jar"

if %ERRORLEVEL% NEQ 0 (
    echo.
    echo Terjadi kesalahan saat menjalankan aplikasi.
    pause
)
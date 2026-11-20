@echo off
cd /d "%~dp0"
java -cp "target\classes" com.parkease.Main
if %ERRORLEVEL% NEQ 0 (
    echo.
    echo Terjadi kesalahan saat menjalankan aplikasi.
    pause
)

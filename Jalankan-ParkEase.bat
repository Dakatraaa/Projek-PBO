@echo off
setlocal
cd /d "%~dp0"
set "JAVA_HOME=%~dp0out\build-tools\jdk-17.0.21+9"
set "PATH=%JAVA_HOME%\bin;%PATH%"

if not exist "%JAVA_HOME%\bin\java.exe" goto missing_tools
if not exist "%~dp0out\build-tools\apache-maven-3.9.16\bin\mvn.cmd" goto missing_tools

call "%~dp0out\build-tools\apache-maven-3.9.16\bin\mvn.cmd" -B -ntp "-Dmaven.repo.local=%~dp0out\maven-repository" clean package
if errorlevel 1 goto build_failed

"%JAVA_HOME%\bin\java.exe" -jar "%~dp0target\parkease-1.0.jar" %*
if errorlevel 1 pause
exit /b

:missing_tools
echo Java 17 atau Maven portable tidak ditemukan di folder out\build-tools.
pause
exit /b 1

:build_failed
echo Build gagal. ParkEase tidak dijalankan agar aplikasi lama tidak terbuka.
echo Tutup ParkEase yang masih berjalan, lalu coba lagi.
pause
exit /b 1

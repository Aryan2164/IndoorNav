@echo off
setlocal
where mysql.exe >nul 2>&1
if errorlevel 1 (
    echo Add the MySQL client to PATH first.
    exit /b 1
)
if not defined INDOORNAV_DB_USERNAME set "INDOORNAV_DB_USERNAME=root"
mysql.exe --user="%INDOORNAV_DB_USERNAME%" --password --execute="CREATE DATABASE IF NOT EXISTS indoornav_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci"
if errorlevel 1 exit /b 1
echo Created or found indoornav_db. Start the real backend to apply Flyway migrations.

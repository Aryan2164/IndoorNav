@echo off
setlocal
set "DASHBOARD_HOST=%INDOORNAV_BIND_ADDRESS%"
if not defined DASHBOARD_HOST set "DASHBOARD_HOST=127.0.0.1"
if "%DASHBOARD_HOST%"=="0.0.0.0" set "DASHBOARD_HOST=127.0.0.1"
start "" "http://%DASHBOARD_HOST%:8080/index.html"

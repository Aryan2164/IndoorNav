@echo off
setlocal
cd /d "%~dp0"
if not defined INDOORNAV_PYTHON set "INDOORNAV_PYTHON=python.exe"
"%INDOORNAV_PYTHON%" -m uvicorn main:app --host 127.0.0.1 --port 8000
exit /b %ERRORLEVEL%

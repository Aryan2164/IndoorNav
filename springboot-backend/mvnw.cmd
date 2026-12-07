@echo off
if exist "%~dp0.tools\apache-maven-3.9.9\bin\mvn.cmd" (
    call "%~dp0.tools\apache-maven-3.9.9\bin\mvn.cmd" %*
) else (
    where mvn.cmd >nul 2>&1
    if errorlevel 1 (
        echo Apache Maven is required. Install Maven and add its bin directory to PATH.
        exit /b 1
    )
    call mvn.cmd %*
)
exit /b %ERRORLEVEL%

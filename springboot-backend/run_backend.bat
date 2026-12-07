@echo off
setlocal
cd /d "%~dp0"
if not defined SPRING_PROFILES_ACTIVE set "SPRING_PROFILES_ACTIVE=demo"
echo Starting IndoorNav Spring Boot backend with profile %SPRING_PROFILES_ACTIVE%
call "%~dp0mvnw.cmd" spring-boot:run
exit /b %ERRORLEVEL%

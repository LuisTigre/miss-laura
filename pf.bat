@echo off
setlocal
title Miss Laura Launcher
cd /d "%~dp0"

echo ===================================================
echo   Starting Miss Laura
echo ===================================================
echo.

echo [1/2] Backend (http://localhost:8081/swagger-ui.html)...
start "Miss Laura backend" cmd /k "cd /d apps\backend && mvnw.cmd spring-boot:run"

echo [2/2] Frontend (http://localhost:5175)...
start "Miss Laura frontend" cmd /k "cd /d apps\frontend && (if not exist node_modules npm install) && npm run dev"

echo.
echo Two windows opened, one per app. Close them to stop.

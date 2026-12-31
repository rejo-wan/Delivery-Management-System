@echo off
setlocal
cd /d "%~dp0"

where java >nul 2>nul
if errorlevel 1 (
  echo Java was not found on PATH. Install JDK 21 x64 and reopen this window.
  pause
  exit /b 1
)
echo Starting Delivery Management System...
echo Data folder (CSV files): %USERPROFILE%\DeliveryManagementSystem
call mvnw.cmd -q javafx:run
if errorlevel 1 (
  echo.
  echo The app exited with an error. See README_WINDOWS10.md - Troubleshooting.
  pause
)
endlocal

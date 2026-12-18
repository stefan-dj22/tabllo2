
@echo off
title Starting Docker Application

echo ====================================
echo   Building and starting application
echo ====================================

REM Build and start Docker containers
docker compose up --build -d --wait

REM Check if Docker started successfully
if errorlevel 1 (
    echo.
    echo ERROR: Docker failed to start!
    pause
    exit /b 1
)

echo.
echo Docker application is running!
echo Opening http://localhost:8080/

REM Open default browser
start "" "http://localhost:8080/"

echo.
echo Done!
timeout /t 3 >nul
exit /b 0

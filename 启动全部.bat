@echo off
title Melanoma Detection - Launcher

echo.
echo ========================================
echo   Melanoma Detection - Start All
echo ========================================
echo.

echo [1/3] Starting Python AI Service (port 8000)...
cd /d "D:\ZFile\Melanoma detection"
start "AI_Service_8000" "D:\ZFile\Melanoma detection\.venv\Scripts\python.exe" -m uvicorn model_api:app --host 127.0.0.1 --port 8000 --reload

timeout /t 3 /nobreak >nul

echo [2/3] Starting Java Backend (port 8888)...
cd /d "d:\ZFile\melanoma-detection-backend"
start "Java_Backend_8888" cmd /k "call mvnw.cmd spring-boot:run"

timeout /t 3 /nobreak >nul

echo [3/3] Starting Vue Frontend (port 5173)...
cd /d "d:\ZFile\melanoma-detection-frontend"
start "Vue_Frontend_5173" cmd /k "npm run dev"

echo.
echo ========================================
echo   All services started!
echo   AI:      http://127.0.0.1:8000
echo   Backend: http://127.0.0.1:8888
echo   Frontend: http://localhost:5173
echo ========================================
echo.
echo Check the windows above for service status
pause

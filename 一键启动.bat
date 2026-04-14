@echo off
chcp 65001 >nul 2>&1
echo ====================================
echo   黑色素瘤检测平台 - 一键启动
echo ====================================
echo.

cd /d "d:\ZFile\melanoma-detection-backend"

:: 终止 8888 端口旧进程
for /f "tokens=5" %%a in ('netstat -ano ^| findstr ":8888" ^| findstr "LISTENING"') do (
    echo 终止旧后端进程 PID=%%a
    taskkill /F /PID %%a >nul 2>&1
)

:: 终止 8000 端口旧进程
for /f "tokens=5" %%a in ('netstat -ano ^| findstr ":8000" ^| findstr "LISTENING"') do (
    echo 终止旧AI进程 PID=%%a
    taskkill /F /PID %%a >nul 2>&1
)

:: 终止 5173 端口旧进程
for /f "tokens=5" %%a in ('netstat -ano ^| findstr ":5173" ^| findstr "LISTENING"') do (
    echo 终止旧前端进程 PID=%%a
    taskkill /F /PID %%a >nul 2>&1
)

echo.
echo [1/3] 启动 Python AI 服务 ...
set "PYTHON=D:\ZFile\Melanoma detection\venv\Scripts\python.exe"
set "PYDIR=D:\ZFile\Melanoma detection"
if exist "%PYTHON%" (
    start /B cmd /c "cd /d "%PYDIR%" && "%PYTHON%" -m uvicorn server:app --host 127.0.0.1 --port 8000 --reload > nul 2>&1"
    echo   OK - AI 服务 http://127.0.0.1:8000
) else (
    echo   警告：未找到 Python venv，跳过 AI 服务
)

echo.
echo [2/3] 启动 Java 后端 ...
start /B cmd /c "cd /d "d:\ZFile\melanoma-detection-backend" && mvn spring-boot:run > nul 2>&1"
echo   OK - 后端 http://127.0.0.1:8888

timeout /t 5 /nobreak >nul

echo.
echo [3/3] 启动 Vue 前端 ...
start /B cmd /c "cd /d "d:\ZFile\melanoma-detection-frontend" && npm run dev > nul 2>&1"
echo   OK - 前端 http://localhost:5173

echo.
echo ====================================
echo   全部服务已启动
echo   前端: http://localhost:5173
echo   后端: http://127.0.0.1:8888
echo   AI:   http://127.0.0.1:8000
echo ====================================
echo.
echo 关闭此窗口即可停止所有服务
pause >nul

# 黑色素瘤检测平台 - 一键启动（Windows PowerShell）
# 使用方式：在 PowerShell 中运行: powershell -ExecutionPolicy Bypass -File "路径\一键全部启动.ps1"
# 或者：右键 .ps1 文件 → "使用 PowerShell 运行"

param(
    [switch]$SkipFrontend   # 加此参数则跳过前端
)

$ErrorActionPreference = 'Stop'

function Get-ProcessByPort($port) {
    $result = netstat -ano | Select-String ":$port\s" | ForEach-Object {
        $parts = $_.Line -split '\s+'
        $parts[-1]
    } | Where-Object { $_ -match '^\d+$' } | Select-Object -First 1
    return $result
}

function Stop-Port($port, $name) {
    $pid = Get-ProcessByPort $port
    if ($pid) {
        Stop-Process -Id $pid -Force -ErrorAction SilentlyContinue
        Write-Host "[停止] $name (端口 $port) PID=$pid" -ForegroundColor DarkGray
    }
}

Write-Host ""
Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  黑色素瘤检测平台 - 启动脚本" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

$pythonDir  = "D:\ZFile\Melanoma detection"
$pythonVenv = "D:\ZFile\Melanoma detection\venv\Scripts\python.exe"
$backendDir = "D:\ZFile\melanoma-detection-backend"
$frontendDir = "D:\ZFile\melanoma-detection-frontend"

# 1. 停止旧进程
Write-Host "[1/4] 清理旧进程..." -ForegroundColor Yellow
Stop-Port 8888 "Java 后端"
Stop-Port 8000 "Python AI 服务"
if (-not $SkipFrontend) { Stop-Port 5173 "Vue 前端" }
Start-Sleep -Seconds 1
Write-Host ""

# 2. 启动 Python AI 服务
Write-Host "[2/4] 启动 Python AI 服务 (端口 8000)..." -ForegroundColor Yellow
if (-not (Test-Path $pythonVenv)) {
    Write-Host "  [错误] Python venv 未找到: $pythonVenv" -ForegroundColor Red
    Write-Host "  请检查路径是否存在，或手动修改脚本中的路径" -ForegroundColor Red
    exit 1
}
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$pythonDir'; & '$pythonVenv' -m uvicorn server:app --host 127.0.0.1 --port 8000 --reload"
Write-Host "  AI 服务启动中... (新窗口)" -ForegroundColor Green
Write-Host ""

# 等待 AI 服务就绪
Write-Host "  等待 AI 服务就绪..." -ForegroundColor Gray
for ($i = 0; $i -lt 30; $i++) {
    try {
        $r = Invoke-WebRequest -Uri "http://127.0.0.1:8000/docs" -TimeoutSec 2 -ErrorAction SilentlyContinue
        if ($r.StatusCode -eq 200) {
            Write-Host "  AI 服务已就绪 (http://127.0.0.1:8000)" -ForegroundColor Green
            break
        }
    } catch {}
    Start-Sleep -Seconds 1
}

# 3. 启动 Java 后端
Write-Host "[3/4] 启动 Java 后端 (端口 8888)..." -ForegroundColor Yellow
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$backendDir'; if (Test-Path 'mvnw.cmd') { .\mvnw.cmd spring-boot:run } else { mvn spring-boot:run }"
Write-Host "  Java 后端启动中... (新窗口)" -ForegroundColor Green
Write-Host ""

# 4. 启动 Vue 前端
if (-not $SkipFrontend) {
    Write-Host "[4/4] 启动 Vue 前端 (端口 5173)..." -ForegroundColor Yellow
    if (-not (Test-Path "$frontendDir\package.json")) {
        Write-Host "  [错误] 前端目录未找到: $frontendDir" -ForegroundColor Red
    } else {
        Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd '$frontendDir'; npm run dev"
        Write-Host "  Vue 前端启动中... (新窗口)" -ForegroundColor Green
    }
    Write-Host ""
}

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  全部服务已启动！" -ForegroundColor Cyan
Write-Host "  AI:      http://127.0.0.1:8000" -ForegroundColor White
Write-Host "  后端:    http://127.0.0.1:8888" -ForegroundColor White
Write-Host "  前端:    http://localhost:5173" -ForegroundColor White
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""
Write-Host "提示: 每个服务都已在独立窗口中运行，关闭对应窗口可停止该服务" -ForegroundColor DarkGray
Write-Host "      如需全部停止，直接关闭所有窗口即可" -ForegroundColor DarkGray
Write-Host ""

# 黑色素瘤检测平台 - 一键启动（仅限 Windows PowerShell）
# 依次启动：Python AI 服务 → Java 后端 → Vue 前端
# 使用方式：右键 .ps1 文件 → "使用 PowerShell 运行"，或复制全部内容粘贴到 PowerShell 窗口

$ErrorActionPreference = 'Continue'

Write-Host "=== 正在启动黑色素瘤检测平台 ===" -ForegroundColor Cyan
Write-Host ""

# 1. 停止占用的旧进程
Write-Host "[1/3] 检查 8888 / 8000 / 5173 端口..." -ForegroundColor Yellow
foreach ($port in @(8888, 8000, 5173)) {
    $p = (netstat -ano | Select-String ":$port\s" | ForEach-Object { $_.Line.Split()[-1] } | Where-Object { $_ -match '^\d+$' } | Select-Object -First 1)
    if ($p) {
        Stop-Process -Id $p -Force -ErrorAction SilentlyContinue
        Write-Host "  已终止旧进程 PID=$p (端口 $port)" -ForegroundColor Gray
    }
}
Write-Host ""

# 2. 启动 Python AI 服务
Write-Host "[2/3] 启动 Python AI 服务 (端口 8000)..." -ForegroundColor Yellow
$pyPath = "D:\ZFile\Melanoma detection\venv\Scripts\python.exe"
$pyScript = "D:\ZFile\Melanoma detection"
if (Test-Path $pyPath) {
    Start-Process -FilePath $pyPath -ArgumentList "-m", "uvicorn", "server:app", "--host", "127.0.0.1", "--port", "8000", "--reload" `
                  -WorkingDirectory $pyScript -NoNewWindow -PassThru | Out-Null
    Write-Host "  Python AI 服务 已启动 (http://127.0.0.1:8000)" -ForegroundColor Green
} else {
    Write-Host "  [警告] Python venv 未找到: $pyPath，跳过 AI 服务" -ForegroundColor Red
}
Write-Host ""

# 3. 启动 Java 后端
Write-Host "[3/3] 启动 Java 后端 (端口 8888)..." -ForegroundColor Yellow
$beDir = "d:\ZFile\melanoma-detection-backend"
Start-Process -FilePath "cmd.exe" -ArgumentList "/c cd `"$beDir`" && mvn spring-boot:run" `
              -WorkingDirectory $beDir -NoNewWindow -PassThru | Out-Null
Write-Host "  Java 后端 已启动 (http://127.0.0.1:8888)" -ForegroundColor Green
Write-Host ""

# 4. 启动 Vue 前端
Write-Host "[4/4] 启动 Vue 前端 (端口 5173)..." -ForegroundColor Yellow
$feDir = "d:\ZFile\melanoma-detection-frontend"
Start-Process -FilePath "cmd.exe" -ArgumentList "/c cd `"$feDir`" && npm run dev" `
              -WorkingDirectory $feDir -NoNewWindow -PassThru | Out-Null
Write-Host "  Vue 前端 已启动 (http://localhost:5173)" -ForegroundColor Green
Write-Host ""

Write-Host "=== 全部服务已启动 ===" -ForegroundColor Cyan
Write-Host "  前端: http://localhost:5173" -ForegroundColor White
Write-Host "  后端: http://127.0.0.1:8888" -ForegroundColor White
Write-Host "  AI:   http://127.0.0.1:8000" -ForegroundColor White
Write-Host ""
Write-Host "按 Ctrl+C 停止所有服务，或关闭此 PowerShell 窗口" -ForegroundColor Gray
Write-Host ""

# 等待任意输入再退出（保持脚本窗口不消失）
Read-Host "运行中... 按 Enter 退出"

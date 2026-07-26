@echo off
chcp 65001 >nul
echo ============================================
echo   AI 恋爱大师 - 本地一键启动
echo ============================================
echo.

cd /d "%~dp0"

echo [1/3] 启动 PostgreSQL 数据库...
docker compose up -d
if errorlevel 1 (
    echo 错误: Docker 启动失败，请确认 Docker Desktop 已运行
    pause
    exit /b 1
)
echo [+] 数据库已启动

echo.
echo [2/3] 检查 Ollama 服务...
ollama list >nul 2>&1
if errorlevel 1 (
    echo [!] Ollama 未运行，本地模型不可用。启动命令: ollama serve
) else (
    echo [+] Ollama 已就绪
)

echo.
echo [3/3] 启动后端服务 (端口 8090) ...
start "AI恋爱大师" java -jar "target\ai-love-master-0.0.1-SNAPSHOT.jar"

echo.
echo 等待服务启动 (约15秒) ...
timeout /t 15 /nobreak >nul

echo.
echo ============================================
echo   服务已启动!
echo   👉 浏览器访问: http://localhost:8090
echo ============================================
echo.
echo   停止服务: 关闭 "AI恋爱大师" 窗口 + docker compose down
echo.
pause

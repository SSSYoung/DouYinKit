@echo off
chcp 65001 >nul
echo ========================================
echo   启动抖音 MCP API 服务器
echo ========================================
echo.

REM 切换到脚本所在目录
cd /d "%~dp0"
cd ..

REM 检查 Python 是否安装
python --version >nul 2>&1
if errorlevel 1 (
    echo [错误] 未找到 Python，请先安装 Python 3.7 或更高版本
    pause
    exit /b 1
)

REM 检查依赖是否安装
python -c "import fastapi" >nul 2>&1
if errorlevel 1 (
    echo [提示] 正在安装依赖包...
    pip install fastapi uvicorn
    if errorlevel 1 (
        echo [错误] 依赖安装失败，请手动运行: pip install fastapi uvicorn
        pause
        exit /b 1
    )
)

REM 检查环境变量
if "%DASHSCOPE_API_KEY%"=="" (
    echo [提示] 未设置 DASHSCOPE_API_KEY 环境变量
    echo [提示] 文本提取功能将不可用，其他功能正常
    echo.
)

REM 启动服务器
echo [信息] 正在启动服务器...
echo.
python scripts\douyin_api_server.py

pause


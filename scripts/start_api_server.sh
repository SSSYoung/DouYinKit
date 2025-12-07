#!/bin/bash

echo "========================================"
echo "  启动抖音 MCP API 服务器"
echo "========================================"
echo ""

# 切换到脚本所在目录
cd "$(dirname "$0")/.."

# 检查 Python 是否安装
if ! command -v python3 &> /dev/null; then
    echo "[错误] 未找到 Python3，请先安装 Python 3.7 或更高版本"
    exit 1
fi

# 检查依赖是否安装
if ! python3 -c "import fastapi" &> /dev/null; then
    echo "[提示] 正在安装依赖包..."
    pip3 install fastapi uvicorn
    if [ $? -ne 0 ]; then
        echo "[错误] 依赖安装失败，请手动运行: pip3 install fastapi uvicorn"
        exit 1
    fi
fi

# 检查环境变量
if [ -z "$DASHSCOPE_API_KEY" ]; then
    echo "[提示] 未设置 DASHSCOPE_API_KEY 环境变量"
    echo "[提示] 文本提取功能将不可用，其他功能正常"
    echo ""
fi

# 启动服务器
echo "[信息] 正在启动服务器..."
echo ""
python3 scripts/douyin_api_server.py


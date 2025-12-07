# MCP API 服务器快速启动指南

## 快速开始

### Windows 用户

1. **双击运行启动脚本**：
   ```
   scripts\start_api_server.bat
   ```

2. **或使用命令行**：
   ```bash
   python scripts\douyin_api_server.py
   ```

### Linux/macOS 用户

1. **使用启动脚本**：
   ```bash
   chmod +x scripts/start_api_server.sh
   ./scripts/start_api_server.sh
   ```

2. **或使用命令行**：
   ```bash
   python3 scripts/douyin_api_server.py
   ```

## 前置要求

### 1. 安装 Python 依赖

```bash
pip install fastapi uvicorn
# 或
pip3 install fastapi uvicorn
```

### 2. 安装 MCP Server

确保已安装 `douyin-mcp-server`：

```bash
# 方式1: 使用 pip
pip install douyin-mcp-server

# 方式2: 使用 uvx（推荐）
uvx douyin-mcp-server

# 方式3: 使用 pipx
pipx install douyin-mcp-server
```

### 3. 配置环境变量（可选）

**文本提取功能需要设置 API Key：**

**Windows (PowerShell):**
```powershell
# 临时设置
$env:DASHSCOPE_API_KEY = "sk-your-api-key-here"

# 永久设置
[System.Environment]::SetEnvironmentVariable('DASHSCOPE_API_KEY', 'sk-your-api-key-here', 'User')
```

**Linux/macOS:**
```bash
# 临时设置
export DASHSCOPE_API_KEY="sk-your-api-key-here"

# 永久设置
echo 'export DASHSCOPE_API_KEY="sk-your-api-key-here"' >> ~/.bashrc
source ~/.bashrc
```

## 启动服务器

启动后，服务器将在 `http://localhost:8000` 运行。

你会看到类似以下输出：

```
╔═══════════════════════════════════════════════╗
║   Douyin MCP API Server                       ║
║   服务器启动中...                              ║
╠═══════════════════════════════════════════════╣
║   本地地址: http://localhost:8000              ║
║   健康检查: http://localhost:8000/health      ║
║   解析接口: http://localhost:8000/api/parse   ║
║   文本提取: http://localhost:8000/api/extract-text ║
╠═══════════════════════════════════════════════╣
║   提示:                                       ║
║   - 确保已安装 douyin-mcp-server              ║
║   - 文本提取需要设置 DASHSCOPE_API_KEY         ║
║   - 按 Ctrl+C 停止服务器                      ║
╚═══════════════════════════════════════════════╝
```

## 测试服务器

### 1. 健康检查

在浏览器中访问：http://localhost:8000/health

或使用 curl：
```bash
curl http://localhost:8000/health
```

应该返回：
```json
{"status": "healthy"}
```

### 2. 测试解析接口

```bash
curl "http://localhost:8000/api/parse?url=https://v.douyin.com/xxxxx/"
```

### 3. 测试文本提取接口

```bash
curl "http://localhost:8000/api/extract-text?url=https://v.douyin.com/xxxxx/"
```

## 配置选项

### 自定义端口和主机

通过环境变量配置：

**Windows:**
```powershell
$env:API_HOST = "localhost"
$env:API_PORT = "8000"
python scripts\douyin_api_server.py
```

**Linux/macOS:**
```bash
export API_HOST=localhost
export API_PORT=8000
python3 scripts/douyin_api_server.py
```

### 自定义 MCP Server 命令

如果 MCP Server 安装在其他位置，可以设置环境变量：

**Windows:**
```powershell
$env:MCP_SERVER_CMD = "python -m douyin_mcp_server"
```

**Linux/macOS:**
```bash
export MCP_SERVER_CMD="python3 -m douyin_mcp_server"
```

## 可用的 API 接口

### 1. 解析视频

```
GET /api/parse?url=<抖音分享链接>
```

**示例：**
```
http://localhost:8000/api/parse?url=https://v.douyin.com/xxxxx/
```

**返回格式：**
```json
{
  "code": 0,
  "msg": "success",
  "data": {
    "aweme_id": "...",
    "desc": "...",
    "video": {...}
  }
}
```

### 2. 提取文本

```
GET /api/extract-text?url=<抖音分享链接>
```

**示例：**
```
http://localhost:8000/api/extract-text?url=https://v.douyin.com/xxxxx/
```

**返回格式：**
```json
{
  "code": 0,
  "msg": "success",
  "data": {
    "text": "提取的文本内容"
  }
}
```

### 3. 健康检查

```
GET /health
```

## 常见问题

### 1. 无法找到 douyin-mcp-server

**问题：** 启动时提示"无法找到 douyin-mcp-server"

**解决方案：**
- 确保已安装 MCP Server：`pip install douyin-mcp-server` 或 `uvx douyin-mcp-server`
- 或设置 `MCP_SERVER_CMD` 环境变量指定命令路径

### 2. 文本提取失败

**问题：** 文本提取接口返回错误

**解决方案：**
- 确保已设置 `DASHSCOPE_API_KEY` 环境变量
- 检查 API Key 是否有效
- 文本提取可能需要较长时间（最多 180 秒）

### 3. 端口被占用

**问题：** 启动时提示端口 8000 已被占用

**解决方案：**
- 修改端口：设置 `API_PORT` 环境变量为其他端口（如 8001）
- 或关闭占用端口的其他程序

### 4. 连接超时

**问题：** 调用接口时超时

**解决方案：**
- 检查网络连接
- 检查 MCP Server 是否正常工作
- 文本提取功能可能需要更长时间，请耐心等待

## 停止服务器

按 `Ctrl+C` 停止服务器。

## 下一步

服务器启动后，可以：

1. 使用桌面客户端连接：运行 `DouYinDownloaderDeskTop/main.py`
2. 在浏览器中测试接口
3. 集成到其他应用中

## 注意事项

- 服务器需要保持运行，客户端才能访问
- 文本提取功能需要有效的阿里云百炼 API 密钥
- 建议在生产环境中限制 CORS 配置，只允许特定域名访问


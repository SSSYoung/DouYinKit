# MCP Server 搭建指南

本指南介绍如何搭建 douyin-mcp-server，用于提取抖音无水印视频链接和视频文案。

## 一、环境准备

### 系统要求

- **操作系统**: Windows / macOS / Linux
- **Python**: 3.10 或更高版本
- **包管理器**: UV（推荐）或 pip

### 检查 Python 版本

```bash
python --version
# 或
python3 --version
```

如果版本低于 3.10，请先升级 Python。

## 二、安装 UV 包管理器（推荐）

UV 是一个快速的 Python 包管理器，可以显著加快依赖安装速度。

### Windows

```powershell
# 使用 PowerShell
irm https://astral.sh/uv/install.ps1 | iex
```

### macOS / Linux

```bash
curl -LsSf https://astral.sh/uv/install.sh | sh
```

### 验证安装

```bash
uv --version
```

## 三、安装 douyin-mcp-server

### 方法一：使用 UV（推荐）

```bash
# 全局安装
uvx douyin-mcp-server

# 或安装到项目目录
uv pip install douyin-mcp-server
```

### 方法二：从源码安装

```bash
# 克隆项目
git clone https://github.com/yzfly/douyin-mcp-server.git
cd douyin-mcp-server

# 安装依赖
uv pip install -r requirements.txt

# 或使用 pip
pip install -r requirements.txt
```

## 四、配置 API 密钥

### 获取阿里云百炼 API 密钥

1. 访问 [阿里云百炼](https://dashscope.console.aliyun.com/)
2. 注册/登录账号
3. 开通 API 服务
4. 在控制台获取 API Key（格式：`sk-xxxxx`）

### 配置环境变量

#### Windows (PowerShell)

**注意**：以下命令需要在 PowerShell 中运行（打开 PowerShell 窗口，复制粘贴命令执行）。

**临时设置**（仅当前 PowerShell 窗口有效，关闭后失效）：
```powershell
$env:DASHSCOPE_API_KEY = "sk-your-api-key-here"
```

**永久设置**（推荐，写入用户环境变量，重启后仍然有效）：
```powershell
# 替换 sk-your-api-key-here 为你的真实 API Key
[System.Environment]::SetEnvironmentVariable('DASHSCOPE_API_KEY', 'sk-your-api-key-here', 'User')
```

**验证设置**：
```powershell
# 关闭并重新打开 PowerShell，然后运行：
$env:DASHSCOPE_API_KEY
# 如果显示你的 API Key，说明设置成功
```

**重要提示**：
- 永久设置后，需要**关闭并重新打开 PowerShell** 才能生效
- 如果是在 Cursor 中使用 MCP Server，需要**重启 Cursor** 才能读取到新的环境变量
- 设置环境变量时，确保将 `sk-your-api-key-here` 替换为你的真实 API Key

#### macOS / Linux

**注意**：以下命令需要在终端（Terminal）中运行。

**临时设置**（仅当前终端窗口有效，关闭后失效）：
```bash
export DASHSCOPE_API_KEY="sk-your-api-key-here"
```

**永久设置**（推荐，添加到配置文件，重启后仍然有效）：
```bash
# 使用 bash
echo 'export DASHSCOPE_API_KEY="sk-your-api-key-here"' >> ~/.bashrc
source ~/.bashrc

# 或使用 zsh
echo 'export DASHSCOPE_API_KEY="sk-your-api-key-here"' >> ~/.zshrc
source ~/.zshrc
```

**验证设置**：
```bash
# 关闭并重新打开终端，然后运行：
echo $DASHSCOPE_API_KEY
# 如果显示你的 API Key，说明设置成功
```

## 五、运行 MCP Server

### 作为 MCP 工具使用

如果已安装到支持 MCP 的应用（如 Claude Desktop、Cherry Studio），配置如下：

**Claude Desktop 配置** (`claude_desktop_config.json`):

```json
{
  "mcpServers": {
    "douyin-mcp": {
      "command": "uvx",
      "args": ["douyin-mcp-server"],
      "env": {
        "DASHSCOPE_API_KEY": "sk-your-api-key-here"
      }
    }
  }
}
```

### 作为独立服务运行

如果需要作为 HTTP API 服务运行，可以使用以下方式：

#### 方法一：使用 FastAPI 包装（需要自定义）

创建一个简单的 HTTP 包装脚本 `api_server.py`:

```python
from fastapi import FastAPI, HTTPException
from douyin_mcp_server.server import get_douyin_download_link, extract_douyin_text
import uvicorn

app = FastAPI(title="Douyin MCP API Server")

@app.get("/api/parse")
async def parse_video(url: str):
    try:
        result = get_douyin_download_link(url)
        return {"code": 0, "data": result}
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))

@app.get("/api/extract-text")
async def extract_text(url: str):
    try:
        result = extract_douyin_text(url)
        return {"code": 0, "data": result}
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))

if __name__ == "__main__":
    uvicorn.run(app, host="0.0.0.0", port=8000)
```

运行服务：

```bash
python api_server.py
```

API 端点：
- `GET /api/parse?url=<douyin_share_link>` - 解析视频链接
- `GET /api/extract-text?url=<douyin_share_link>` - 提取视频文本

## 六、Android App 集成

### 方式一：使用公开解析接口

Android App 可以直接使用公开的解析接口（如 `douyin.wtf`），无需搭建自己的服务器。

### 方式二：连接本地 MCP Server

如果需要使用自己的 MCP Server，可以：

1. 在本地运行 MCP Server（使用上面的 HTTP API 包装）
2. 修改 Android App 中的 API 地址

**修改 `app/src/main/java/com/young/douyindownloader/network/DouyinApi.kt`:**

```kotlin
object DouyinApiClient {
    // 改为本地服务器地址
    private const val BASE_URL = "http://your-local-ip:8000/"
    
    // ... 其他代码
}
```

**注意事项：**
- 确保手机和电脑在同一网络
- 防火墙需要允许相应端口
- 如果使用 HTTPS，需要配置证书

## 七、可用工具说明

### `get_douyin_download_link`

获取抖音视频的无水印下载链接。

**特点：**
- 无需 API 密钥
- 返回视频下载地址和基本信息

### `extract_douyin_text`

提取视频中的文本内容（通过语音识别）。

**特点：**
- 需要 `DASHSCOPE_API_KEY`
- 自动提取音频并转换为文本
- 支持多种识别模型

### `parse_douyin_video_info`

轻量级视频信息解析。

**特点：**
- 仅解析基本信息，不下载视频
- 快速响应

## 八、常见问题

### 1. 安装依赖失败

**问题：** `uv pip install` 失败

**解决：**
- 检查 Python 版本（需要 3.10+）
- 尝试使用 `pip` 替代 `uv`
- 检查网络连接和代理设置

### 2. API 密钥无效

**问题：** 提示 API Key 错误

**解决：**
- 确认环境变量设置正确
- 检查 API Key 格式（应以 `sk-` 开头）
- 确认已在阿里云控制台开通服务

### 3. 解析失败

**问题：** 无法解析抖音链接

**解决：**
- 确认链接格式正确
- 检查网络连接
- 尝试更新到最新版本

### 4. Android App 连接本地服务器失败

**问题：** 无法连接到本地 MCP Server

**解决：**
- 确认服务器正在运行
- 检查 IP 地址是否正确（使用 `ipconfig` 或 `ifconfig` 查看）
- 确认防火墙允许端口访问
- Android 9+ 需要配置网络安全策略（已在 AndroidManifest.xml 中添加 `usesCleartextTraffic`）

## 九、参考资料

- [douyin-mcp-server GitHub](https://github.com/yzfly/douyin-mcp-server)
- [阿里云百炼 API 文档](https://help.aliyun.com/zh/model-studio/)
- [MCP 协议文档](https://modelcontextprotocol.io/)

## 十、免责声明

- 本项目仅供学习和研究使用
- 使用本项目需要遵守抖音服务条款和相关法律法规
- 禁止用于商业用途或侵犯他人权益
- 开发者不承担因使用本项目而产生的任何法律责任


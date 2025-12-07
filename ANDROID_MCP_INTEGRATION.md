# Android App 调用 MCP Server 架构说明

## 重要说明

**Android 应用不能直接调用 MCP Server**，因为：
- MCP (Model Context Protocol) 是基于 **stdio（标准输入输出）** 的协议
- 主要用于 AI 助手（如 Cursor、Claude Desktop）与外部服务的通信
- Android 应用需要使用 **HTTP REST API** 来调用远程服务

## 当前实现方式

### 方式一：直接调用公开的 HTTP API（当前使用）

当前 Android 应用直接调用公开的解析接口，不依赖 MCP Server。

#### 调用流程

```
用户输入链接
    ↓
MainActivity (UI层)
    ↓
MainViewModel (业务逻辑)
    ↓
VideoParser (解析服务)
    ↓
DouyinApi (Retrofit接口)
    ↓
HTTP请求 → https://api.douyin.wtf/api?url=...
    ↓
返回 JSON 数据
    ↓
解析为 VideoInfo
    ↓
下载视频
```

#### 代码位置

**1. API 接口定义** - `app/src/main/java/com/young/douyindownloader/network/DouyinApi.kt`

```kotlin
interface DouyinApi {
    @GET
    suspend fun parseVideo(@Url url: String): Response<ParseResponse>
}

object DouyinApiClient {
    private const val BASE_URL = "https://api.douyin.wtf/"
    // ...
}
```

**2. 调用位置** - `app/src/main/java/com/young/douyindownloader/service/VideoParser.kt`

```kotlin
// 构建 API URL
val apiUrl = LinkParser.buildParseUrl(shareLink)
// 调用解析接口
val response = api.parseVideo(apiUrl)
```

**3. 构建 API URL** - `app/src/main/java/com/young/douyindownloader/util/LinkParser.kt`

```kotlin
fun buildParseUrl(shareLink: String): String {
    val encodedUrl = java.net.URLEncoder.encode(shareLink, "UTF-8")
    return "https://api.douyin.wtf/api?url=$encodedUrl"
}
```

## 方式二：通过 HTTP 包装调用自己的 MCP Server

如果想使用自己的 MCP Server，需要先将其包装成 HTTP API。

### 架构图

```
┌─────────────┐         ┌──────────────┐         ┌─────────────┐
│  Android    │  HTTP   │  HTTP API    │  stdio  │   MCP       │
│   App       │ ──────> │  Server      │ ──────> │   Server    │
│ (Retrofit)  │         │ (FastAPI)    │         │ (douyin-mcp)│
└─────────────┘         └──────────────┘         └─────────────┘
```

### 实现步骤

#### 步骤 1：创建 HTTP API 包装服务器

创建一个 Python FastAPI 服务器，将 MCP Server 的功能暴露为 HTTP API：

```python
# api_server.py
from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
import subprocess
import json
import os

app = FastAPI(title="Douyin MCP API Server")

# 允许跨域（Android 需要）
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

def call_mcp_server(method: str, params: dict):
    """调用 MCP Server"""
    # 设置环境变量
    env = os.environ.copy()
    if os.getenv("DASHSCOPE_API_KEY"):
        env["DASHSCOPE_API_KEY"] = os.getenv("DASHSCOPE_API_KEY")
    
    # 构建 MCP 请求
    request = {
        "jsonrpc": "2.0",
        "id": 1,
        "method": method,
        "params": params
    }
    
    # 调用 MCP Server（使用 subprocess）
    process = subprocess.Popen(
        ["uvx", "douyin-mcp-server"],
        stdin=subprocess.PIPE,
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        text=True,
        env=env
    )
    
    stdout, stderr = process.communicate(json.dumps(request))
    
    if process.returncode != 0:
        raise Exception(f"MCP Server error: {stderr}")
    
    return json.loads(stdout)

@app.get("/api/parse")
async def parse_video(url: str):
    """解析视频链接"""
    try:
        result = call_mcp_server("tools/call", {
            "name": "get_douyin_download_link",
            "arguments": {"share_link": url}
        })
        return {"code": 0, "data": result.get("result", {})}
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))

@app.get("/api/extract-text")
async def extract_text(url: str):
    """提取视频文本"""
    try:
        result = call_mcp_server("tools/call", {
            "name": "extract_douyin_text",
            "arguments": {"share_link": url}
        })
        return {"code": 0, "data": result.get("result", {})}
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))

if __name__ == "__main__":
    import uvicorn
    uvicorn.run(app, host="0.0.0.0", port=8000)
```

#### 步骤 2：启动 HTTP API 服务器

```bash
# 安装依赖
pip install fastapi uvicorn

# 运行服务器
python api_server.py
```

服务器将在 `http://localhost:8000` 启动。

#### 步骤 3：修改 Android App 的 API 地址

修改 `app/src/main/java/com/young/douyindownloader/network/DouyinApi.kt`：

```kotlin
object DouyinApiClient {
    // 改为你的服务器地址（确保手机能访问）
    // 如果是本地电脑，使用电脑的局域网 IP，例如：http://192.168.1.100:8000/
    private const val BASE_URL = "http://your-server-ip:8000/"
    
    fun create(): DouyinApi {
        // ... 保持不变
    }
}
```

#### 步骤 4：确保网络连通

**如果在本地测试：**
- 确保手机和电脑在同一 WiFi 网络
- 查找电脑的局域网 IP：
  - Windows: `ipconfig` 查看 IPv4 地址
  - macOS/Linux: `ifconfig` 或 `ip addr`
- 修改 AndroidManifest.xml 允许明文 HTTP（已在项目中配置）：
```xml
<application
    android:usesCleartextTraffic="true"
    ...>
```

**如果部署到服务器：**
- 使用 HTTPS（更安全）
- 配置域名和证书

## 完整调用流程示例

### 场景：用户点击"解析并下载"按钮

```
1. MainActivity.kt
   用户输入链接 → 点击按钮 → btnDownload.setOnClickListener

2. MainViewModel.kt
   parseAndDownload(shareText) → 更新 UI 状态为 Loading

3. VideoParser.kt
   parseVideo(shareText)
   ├─ LinkParser.extractVideoUrl() → 提取链接
   ├─ LinkParser.buildParseUrl() → 构建 API URL
   └─ api.parseVideo(apiUrl) → HTTP GET 请求

4. DouyinApi.kt (Retrofit)
   GET https://api.douyin.wtf/api?url=编码后的链接
   
5. 服务器响应
   {
     "code": 0,
     "data": {
       "aweme_id": "...",
       "desc": "...",
       "video": { ... },
       ...
     }
   }

6. VideoParser.kt
   解析响应 → convertToVideoInfo() → 返回 VideoInfo

7. MainViewModel.kt
   收到 VideoInfo → 更新 UI → 开始下载

8. DownloadService.kt
   下载视频文件 → 保存到本地
```

## 代码关键点

### 1. Retrofit 接口定义

```kotlin
interface DouyinApi {
    // 使用 @Url 可以传入完整 URL（覆盖 baseUrl）
    @GET
    suspend fun parseVideo(@Url url: String): Response<ParseResponse>
}
```

### 2. 协程异步调用

```kotlin
suspend fun parseVideo(shareText: String): Result<VideoInfo> = withContext(Dispatchers.IO) {
    // IO 操作在 IO 线程池执行
    val response = api.parseVideo(apiUrl)
    // ...
}
```

### 3. 错误处理

```kotlin
parseResult.fold(
    onSuccess = { videoInfo -> /* 成功处理 */ },
    onFailure = { error -> /* 错误处理 */ }
)
```

## 测试自己的 API 服务器

### 使用 curl 测试

```bash
# 测试解析接口
curl "http://localhost:8000/api/parse?url=https://v.douyin.com/xxxxx/"

# 测试文本提取接口
curl "http://localhost:8000/api/extract-text?url=https://v.douyin.com/xxxxx/"
```

### 在 Android App 中测试

1. 确保手机和服务器在同一网络
2. 修改 `BASE_URL` 为服务器地址
3. 运行应用并测试

## 总结

- ✅ **当前实现**：直接调用公开的 HTTP API（简单、快速）
- ✅ **使用 MCP Server**：需要 HTTP 包装层（更灵活，可扩展）
- ✅ **Android 调用方式**：使用 Retrofit + Kotlin Coroutines
- ✅ **网络请求**：异步执行，不阻塞 UI 线程

选择哪种方式：
- **公开 API**：适合快速开发，无需维护服务器
- **自建 API + MCP**：适合需要更多控制、扩展功能的场景


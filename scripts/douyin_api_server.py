#!/usr/bin/env python3
"""
抖音 MCP Server HTTP API 包装
将 MCP Server 的功能暴露为 HTTP REST API，供 Android 应用调用
"""

from fastapi import FastAPI, HTTPException, Query
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse
import subprocess
import json
import os
import sys
from typing import Optional

app = FastAPI(
    title="Douyin MCP API Server",
    description="将 douyin-mcp-server 包装为 HTTP API",
    version="1.0.0"
)

# 配置 CORS（允许 Android 应用跨域访问）
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],  # 生产环境应该限制具体域名
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


def call_mcp_tool(tool_name: str, arguments: dict, timeout: int = 120) -> dict:
    """
    调用 MCP Server 的工具（支持完整的 MCP 协议握手）
    
    Args:
        tool_name: 工具名称，如 'get_douyin_download_link'
        arguments: 工具参数
        timeout: 超时时间（秒），默认120秒
    
    Returns:
        MCP Server 的响应结果
    """
    # 获取 API Key（如果设置了）
    env = os.environ.copy()
    api_key = os.getenv("DASHSCOPE_API_KEY")
    if api_key:
        env["DASHSCOPE_API_KEY"] = api_key
    
    # 从环境变量读取 MCP Server 命令（如果设置了）
    mcp_cmd_env = os.getenv("MCP_SERVER_CMD")
    if mcp_cmd_env:
        # 支持空格分隔的命令，如 "uvx douyin-mcp-server"
        cmd_options = [mcp_cmd_env.split()]
    else:
        # 默认尝试多种命令方式
        cmd_options = [
            ["douyin-mcp-server"],
            ["python", "-m", "douyin_mcp_server"],
            ["uvx", "douyin-mcp-server"],
            ["python3", "-m", "douyin_mcp_server"],
        ]
    
    process = None
    used_cmd = None
    
    for cmd in cmd_options:
        try:
            process = subprocess.Popen(
                cmd,
                stdin=subprocess.PIPE,
                stdout=subprocess.PIPE,
                stderr=subprocess.PIPE,
                text=True,
                encoding='utf-8',  # 明确指定 UTF-8 编码
                errors='replace',  # 遇到无法解码的字符时替换而不是报错
                env=env,
                bufsize=0  # 无缓冲，立即刷新
            )
            used_cmd = " ".join(cmd)
            break
        except FileNotFoundError:
            continue
    
    if process is None:
        error_msg = (
            "无法找到 douyin-mcp-server，请确保已正确安装。\n"
            "安装方式：\n"
            "  - pip install douyin-mcp-server\n"
            "  - 或使用 uvx: uvx douyin-mcp-server\n"
            "  - 或设置环境变量 MCP_SERVER_CMD 指定命令路径"
        )
        raise Exception(error_msg)
    
    try:
        # 构建完整的 MCP 协议请求序列
        # 步骤1: initialize 请求
        init_request = {
            "jsonrpc": "2.0",
            "id": 1,
            "method": "initialize",
            "params": {
                "protocolVersion": "2024-11-05",
                "capabilities": {},
                "clientInfo": {
                    "name": "douyin-api-server",
                    "version": "1.0.0"
                }
            }
        }
        
        # 步骤2: initialized 通知
        initialized_notification = {
            "jsonrpc": "2.0",
            "method": "notifications/initialized"
        }
        
        # 步骤3: 工具调用请求
        tool_request = {
            "jsonrpc": "2.0",
            "id": 2,
            "method": "tools/call",
            "params": {
                "name": tool_name,
                "arguments": arguments
            }
        }
        
        # 将所有请求组合在一起发送（MCP Server 应该能处理多行输入）
        full_request = "\n".join([
            json.dumps(init_request),
            json.dumps(initialized_notification),
            json.dumps(tool_request)
        ]) + "\n"
        
        # 发送请求并获取响应
        stdout, stderr = process.communicate(full_request, timeout=timeout)
        
        if process.returncode != 0:
            error_detail = stderr if stderr else "未知错误"
            raise Exception(f"MCP Server 错误 (命令: {used_cmd}): {error_detail}")
        
        # 检查 stdout 是否为 None 或空
        if stdout is None:
            stderr_output = stderr if stderr else "无错误信息"
            raise Exception(f"MCP Server 无响应输出。Stderr: {stderr_output[:500]}")
        
        stdout_str = stdout.strip() if stdout else ""
        if not stdout_str:
            stderr_output = stderr if stderr else "无错误信息"
            raise Exception(f"MCP Server 返回空响应。Stderr: {stderr_output[:500]}")
        
        # 解析响应（可能有多行响应）
        # 按行分割响应
        response_lines = [line.strip() for line in stdout_str.split("\n") if line and line.strip()]
        
        if not response_lines:
            raise Exception(f"MCP Server 返回空响应。原始输出: {stdout[:500]}")
        
        # 查找工具调用的响应（id=2）
        tool_response = None
        for line in response_lines:
            try:
                response = json.loads(line)
                # 查找 id 为 2 的响应（工具调用）
                if response.get("id") == 2:
                    tool_response = response
                    break
            except json.JSONDecodeError:
                continue
        
        if tool_response is None:
            # 如果没有找到工具响应，尝试使用最后一行
            try:
                tool_response = json.loads(response_lines[-1])
            except (json.JSONDecodeError, IndexError):
                raise Exception(f"无法找到工具调用响应。所有响应行数: {len(response_lines)}, 前500字符: {stdout[:500]}")
        
        if "error" in tool_response:
            error_info = tool_response["error"]
            if isinstance(error_info, dict):
                error_msg = error_info.get("message", str(error_info))
                error_code = error_info.get("code", "")
            else:
                error_msg = str(error_info)
                error_code = ""
            
            error_detail = f"MCP Server 返回错误: {error_msg}"
            if error_code:
                error_detail += f" (代码: {error_code})"
            raise Exception(error_detail)
        
        return tool_response.get("result", {})
        
    except subprocess.TimeoutExpired:
        process.kill()
        process.wait()
        raise Exception(f"MCP Server 调用超时（超过 {timeout} 秒），请检查网络连接或重试")
    except Exception as e:
        # 确保进程被清理
        if process and process.poll() is None:
            process.kill()
            try:
                process.wait(timeout=5)
            except:
                pass
        raise
    finally:
        # 清理资源
        try:
            if process.stdin:
                process.stdin.close()
            if process.stdout:
                process.stdout.close()
            if process.stderr:
                process.stderr.close()
            if process.poll() is None:
                process.terminate()
                try:
                    process.wait(timeout=5)
                except:
                    process.kill()
        except:
            pass


@app.get("/")
async def root():
    """API 根路径"""
    return {
        "message": "Douyin MCP API Server",
        "version": "1.0.0",
        "endpoints": {
            "parse": "/api/parse?url=<douyin_share_link>",
            "extract_text": "/api/extract-text?url=<douyin_share_link>",
            "health": "/health"
        }
    }


@app.get("/health")
async def health_check():
    """健康检查"""
    return {"status": "healthy"}


@app.get("/api/parse")
async def parse_video(url: str = Query(..., description="抖音分享链接")):
    """
    解析抖音视频信息并获取无水印下载链接
    
    参数:
        url: 抖音分享链接
    
    返回:
        视频信息和下载链接
    """
    try:
        result = call_mcp_tool("get_douyin_download_link", {
            "share_link": url
        })
        
        # 统一返回格式
        return JSONResponse(content={
            "code": 0,
            "msg": "success",
            "data": result
        })
        
    except Exception as e:
        return JSONResponse(
            status_code=500,
            content={
                "code": -1,
                "msg": str(e),
                "data": None
            }
        )


@app.get("/api/extract-text")
async def extract_text(url: str = Query(..., description="抖音分享链接")):
    """
    提取抖音视频中的文本内容（通过语音识别）
    
    参数:
        url: 抖音分享链接
    
    返回:
        提取的文本内容
    
    注意: 需要设置 DASHSCOPE_API_KEY 环境变量
    """
    try:
        # 检查 API Key
        if not os.getenv("DASHSCOPE_API_KEY"):
            raise Exception("未设置 DASHSCOPE_API_KEY 环境变量，文本提取功能需要阿里云百炼 API 密钥")
        
        # 文本提取可能需要更长时间，设置超时为 180 秒
        result = call_mcp_tool("extract_douyin_text", {
            "share_link": url
        }, timeout=180)
        
        return JSONResponse(content={
            "code": 0,
            "msg": "success",
            "data": result
        })
        
    except Exception as e:
        return JSONResponse(
            status_code=500,
            content={
                "code": -1,
                "msg": str(e),
                "data": None
            }
        )


if __name__ == "__main__":
    import uvicorn
    
    # 从环境变量读取配置
    host = os.getenv("API_HOST", "0.0.0.0")
    port = int(os.getenv("API_PORT", "8000"))
    
    # 显示配置信息
    local_url = f"http://localhost:{port}" if host == "0.0.0.0" else f"http://{host}:{port}"
    
    print(f"""
╔═══════════════════════════════════════════════╗
║   Douyin MCP API Server                       ║
║   服务器启动中...                              ║
╠═══════════════════════════════════════════════╣
║   本地地址: {local_url:<35} ║
║   健康检查: {local_url}/health                 ║
║   解析接口: {local_url}/api/parse             ║
║   文本提取: {local_url}/api/extract-text       ║
╠═══════════════════════════════════════════════╣
║   提示:                                       ║
║   - 确保已安装 douyin-mcp-server              ║
║   - 文本提取需要设置 DASHSCOPE_API_KEY         ║
║   - 按 Ctrl+C 停止服务器                      ║
╚═══════════════════════════════════════════════╝
    """)
    
    try:
        uvicorn.run(app, host=host, port=port, log_level="info")
    except KeyboardInterrupt:
        print("\n\n服务器已停止")
    except Exception as e:
        print(f"\n\n服务器启动失败: {e}")
        sys.exit(1)


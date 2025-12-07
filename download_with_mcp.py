#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
使用 douyin-mcp-server 下载抖音视频
自动调用 MCP Server 获取下载链接，然后下载视频
"""

import subprocess
import json
import os
import sys
import urllib.request
import urllib.parse

def call_mcp_server(share_link: str):
    """
    调用 douyin-mcp-server 获取视频下载链接
    """
    # 构建 MCP JSON-RPC 请求
    request = {
        "jsonrpc": "2.0",
        "id": 1,
        "method": "tools/call",
        "params": {
            "name": "parse_douyin_video_info",
            "arguments": {
                "share_link": share_link
            }
        }
    }
    
    # 尝试不同的命令方式
    cmd_options = [
        ["douyin-mcp-server"],
        ["python", "-m", "douyin_mcp_server"],
        ["uvx", "douyin-mcp-server"],
    ]
    
    process = None
    for cmd in cmd_options:
        try:
            process = subprocess.Popen(
                cmd,
                stdin=subprocess.PIPE,
                stdout=subprocess.PIPE,
                stderr=subprocess.PIPE,
                text=True,
                timeout=30
            )
            break
        except FileNotFoundError:
            continue
    
    if process is None:
        raise Exception("无法找到 douyin-mcp-server，请确保已正确安装")
    
    # 发送请求并获取响应
    stdout, stderr = process.communicate(json.dumps(request) + "\n", timeout=30)
    
    if process.returncode != 0:
        raise Exception(f"MCP Server 错误: {stderr}")
    
    # 解析响应
    if stdout.strip():
        response = json.loads(stdout.strip())
        if "error" in response:
            raise Exception(f"MCP Server 返回错误: {response['error']}")
        return response.get("result", {})
    else:
        raise Exception("MCP Server 无响应")


def download_video(url: str, output_file: str):
    """
    下载视频文件
    """
    print(f"开始下载视频...")
    print(f"下载链接: {url}")
    print(f"保存位置: {output_file}")
    
    # 设置请求头
    headers = {
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36',
        'Referer': 'https://www.douyin.com/',
        'Accept': '*/*',
    }
    
    try:
        req = urllib.request.Request(url, headers=headers)
        
        with urllib.request.urlopen(req, timeout=30) as response:
            total_size = int(response.headers.get('Content-Length', 0))
            downloaded = 0
            
            with open(output_file, 'wb') as f:
                while True:
                    chunk = response.read(8192)
                    if not chunk:
                        break
                    f.write(chunk)
                    downloaded += len(chunk)
                    
                    if total_size > 0:
                        progress = (downloaded / total_size) * 100
                        print(f"\r下载进度: {progress:.1f}% ({downloaded}/{total_size} 字节)", end='', flush=True)
        
        print(f"\n✅ 视频下载完成！")
        file_size = os.path.getsize(output_file)
        print(f"文件大小: {file_size} 字节 ({file_size / 1024 / 1024:.2f} MB)")
        return True
        
    except Exception as e:
        print(f"\n❌ 下载失败: {e}")
        return False


def main():
    share_link = "https://v.douyin.com/3wtEnx1xoZg/"
    
    print("=" * 60)
    print("使用 douyin-mcp-server 下载抖音视频")
    print("=" * 60)
    print(f"分享链接: {share_link}\n")
    
    try:
        # 调用 MCP Server 获取视频信息
        print("正在通过 douyin-mcp-server 获取视频信息...")
        video_info = call_mcp_server(share_link)
        
        if not video_info or "download_url" not in video_info:
            print("❌ 无法获取下载链接")
            sys.exit(1)
        
        download_url = video_info["download_url"]
        video_id = video_info.get("video_id", "unknown")
        title = video_info.get("title", "video")
        
        print(f"✅ 获取视频信息成功！")
        print(f"视频ID: {video_id}")
        print(f"标题: {title}\n")
        
        # 清理文件名
        safe_title = "".join(c for c in title if c.isalnum() or c in (' ', '-', '_')).strip()[:50]
        output_file = f"video_{video_id}_{safe_title}.mp4"
        
        # 如果文件已存在，询问是否覆盖
        if os.path.exists(output_file):
            file_size = os.path.getsize(output_file)
            print(f"⚠️  文件已存在: {output_file} ({file_size} 字节)")
            response = input("是否覆盖？(y/n): ").strip().lower()
            if response != 'y':
                print("取消下载")
                sys.exit(0)
        
        # 下载视频
        success = download_video(download_url, output_file)
        
        if success:
            print(f"\n📁 视频已保存到: {os.path.abspath(output_file)}")
        else:
            sys.exit(1)
            
    except Exception as e:
        print(f"\n❌ 错误: {e}")
        sys.exit(1)


if __name__ == "__main__":
    main()



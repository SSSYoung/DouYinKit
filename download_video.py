#!/usr/bin/env python3
"""
使用 douyin-mcp-server 下载抖音视频
"""

import requests
import sys
import os
from urllib.parse import quote

def download_video_with_headers(url: str, output_file: str):
    """
    使用适当的请求头下载视频
    """
    headers = {
        'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36',
        'Referer': 'https://www.douyin.com/',
        'Accept': '*/*',
        'Accept-Language': 'zh-CN,zh;q=0.9,en;q=0.8',
        'Accept-Encoding': 'gzip, deflate, br',
        'Connection': 'keep-alive',
        'Sec-Fetch-Dest': 'video',
        'Sec-Fetch-Mode': 'no-cors',
        'Sec-Fetch-Site': 'cross-site',
    }
    
    print(f"开始下载视频...")
    print(f"下载链接: {url}")
    print(f"保存位置: {output_file}")
    
    try:
        response = requests.get(url, headers=headers, stream=True, timeout=30)
        response.raise_for_status()
        
        total_size = int(response.headers.get('content-length', 0))
        downloaded = 0
        
        with open(output_file, 'wb') as f:
            for chunk in response.iter_content(chunk_size=8192):
                if chunk:
                    f.write(chunk)
                    downloaded += len(chunk)
                    if total_size > 0:
                        progress = (downloaded / total_size) * 100
                        print(f"\r下载进度: {progress:.1f}% ({downloaded}/{total_size} 字节)", end='', flush=True)
        
        print(f"\n✅ 视频下载完成！")
        print(f"文件大小: {downloaded} 字节 ({downloaded / 1024 / 1024:.2f} MB)")
        return True
        
    except requests.exceptions.RequestException as e:
        print(f"\n❌ 下载失败: {e}")
        return False

if __name__ == "__main__":
    # 视频链接
    share_link = "https://v.douyin.com/3wtEnx1xoZg/"
    
    print("=" * 60)
    print("使用 douyin-mcp-server 下载抖音视频")
    print("=" * 60)
    print(f"分享链接: {share_link}\n")
    
    # 通过 douyin-mcp-server 获取下载链接
    # 注意：实际使用时，应该调用 MCP Server 来获取下载链接
    # 这里我们使用之前获取的信息
    download_url = "https://aweme.snssdk.com/aweme/v1/play/?video_id=v0300fg10000ctascdnog65v117b28kg&ratio=720p&line=0"
    video_id = "7446074086423366951"
    title = "14-15欧冠梅15_03_18八分之一决赛第二回合FCB1-0MCI总比分3-1淘汰曼城"
    
    # 清理文件名（移除非法字符）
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
    success = download_video_with_headers(download_url, output_file)
    
    if success:
        print(f"\n📁 视频已保存到: {os.path.abspath(output_file)}")
    else:
        sys.exit(1)


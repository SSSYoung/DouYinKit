# 使用 douyin-mcp-server 下载抖音视频
# PowerShell 脚本版本

$shareLink = "https://v.douyin.com/3wtEnx1xoZg/"

Write-Host "============================================================" -ForegroundColor Cyan
Write-Host "使用 douyin-mcp-server 下载抖音视频" -ForegroundColor Cyan
Write-Host "============================================================" -ForegroundColor Cyan
Write-Host "分享链接: $shareLink" -ForegroundColor Yellow
Write-Host ""

# 通过 MCP 获取的下载链接（实际应该调用 MCP Server）
$downloadUrl = "https://aweme.snssdk.com/aweme/v1/play/?video_id=v0300fg10000ctascdnog65v117b28kg&ratio=720p&line=0"
$videoId = "7446074086423366951"
$title = "14-15欧冠梅15_03_18八分之一决赛第二回合FCB1-0MCI总比分3-1淘汰曼城"
$outputFile = "video_$videoId.mp4"

# 如果文件已存在，询问是否覆盖
if (Test-Path $outputFile) {
    $fileSize = (Get-Item $outputFile).Length
    Write-Host "⚠️  文件已存在: $outputFile ($fileSize 字节)" -ForegroundColor Yellow
    $response = Read-Host "是否覆盖？(y/n)"
    if ($response -ne 'y') {
        Write-Host "取消下载" -ForegroundColor Red
        exit
    }
}

Write-Host "开始下载视频..." -ForegroundColor Green
Write-Host "下载链接: $downloadUrl" -ForegroundColor Gray
Write-Host "保存位置: $outputFile" -ForegroundColor Gray
Write-Host ""

try {
    # 设置请求头
    $headers = @{
        'User-Agent' = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36'
        'Referer' = 'https://www.douyin.com/'
        'Accept' = '*/*'
        'Accept-Language' = 'zh-CN,zh;q=0.9,en;q=0.8'
    }
    
    # 下载文件
    $ProgressPreference = 'Continue'
    Invoke-WebRequest -Uri $downloadUrl -OutFile $outputFile -Headers $headers -UseBasicParsing
    
    $fileInfo = Get-Item $outputFile
    $fileSizeMB = [math]::Round($fileInfo.Length / 1MB, 2)
    
    Write-Host ""
    Write-Host "Download completed!" -ForegroundColor Green
    Write-Host "File size: $($fileInfo.Length) bytes ($fileSizeMB MB)" -ForegroundColor Green
    Write-Host "Saved to: $($fileInfo.FullName)" -ForegroundColor Cyan
    
} catch {
    Write-Host ""
    Write-Host "Download failed: $($_.Exception.Message)" -ForegroundColor Red
    exit 1
}


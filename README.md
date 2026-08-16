# 抖音工具箱（Flutter 版）

抖音无水印视频下载 & 音频提取工具，基于 Flutter 重写自原 Android 原生版本（Android 版代码见 [android-legacy](../../tree/android-legacy) 分支）。

> ⚠️ 仅供个人学习交流使用，请尊重原作者版权，勿用于商业用途。

## 功能

- **视频下载**：粘贴抖音分享链接 → 解析出无水印视频 → 确认后下载并保存到相册
- **音频提取**：解析链接后提取视频音轨为 `.m4a`，支持试听播放
- **历史记录**：下载/提取记录本地持久化（sqflite），可查看、回放
- **暗色渐变 UI**：玻璃拟态风格，与原 Android 版视觉一致

解析原理：抖音分享短链重定向获取 video_id → 请求 `iesdouyin.com/share/video/{id}` 分享页，从 SSR 注入的 `_ROUTER_DATA` 中提取 `videoInfoRes`，将 `playwm` 替换为 `play` 得到无水印地址。注意分享页需要 `ttwid` Cookie 才会返回数据（首次请求拿 Cookie，二次请求拿数据）。

## 技术栈

| 模块 | 方案 |
|---|---|
| 状态管理 | Riverpod（Notifier） |
| 网络 | dio + cookie_jar（ttwid Cookie 管理） |
| 相册保存 | photo_manager |
| 音频提取 | MethodChannel 调原生 API：Android `MediaExtractor + MediaMuxer`，iOS `AVAssetExportSession` |
| 音频播放 | just_audio |
| 本地存储 | sqflite + path_provider |

## 项目结构

```
lib/
├── data/            # 数据模型、历史数据库
├── providers/       # Riverpod 状态管理
├── services/        # 解析/下载/音频提取服务
├── theme/           # 主题与配色
├── ui/              # 页面与公共组件
└── utils/           # 链接解析等工具
```

## 构建

```bash
flutter pub get
flutter test
flutter build apk --debug      # Android
flutter build ios              # iOS（需 Mac + Xcode）
```

国内网络如遇依赖下载问题，参考 `android/mirror-init.gradle` 配置 Aliyun Maven 镜像（可拷贝到 `~/.gradle/init.d/` 全局生效）。

## 交互流程

两个功能页均为两步式：

1. **解析**：粘贴链接点击解析，展示视频标题/作者/封面
2. **确认下载/提取**：点击第二个按钮才真正开始下载或提取

## 分支说明

- `main` / `develop`：Flutter 版（当前）
- `android-legacy`：原 Android 原生版（Kotlin，OkHttp + MediaExtractor + Room）

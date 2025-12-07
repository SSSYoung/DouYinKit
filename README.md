# 抖音无水印视频下载器

一个简单易用的 Android 应用，用于下载抖音无水印视频。

## 功能特性

- ✅ 解析抖音分享链接
- ✅ 获取无水印视频下载链接
- ✅ 下载视频到本地存储
- ✅ 显示视频信息和封面
- ✅ 实时显示下载进度
- ✅ 简洁美观的 Material Design UI

## 技术栈

- **语言**: Kotlin
- **架构**: MVVM (Model-View-ViewModel)
- **网络**: Retrofit + OkHttp
- **异步**: Kotlin Coroutines
- **图片加载**: Coil
- **UI**: Material Design Components
- **生命周期**: AndroidX Lifecycle Components

## 项目结构

```
app/src/main/java/com/young/douyindownloader/
├── MainActivity.kt              # 主 Activity
├── data/
│   └── VideoInfo.kt            # 数据模型
├── network/
│   └── DouyinApi.kt            # 网络 API 接口
├── service/
│   ├── DownloadService.kt      # 视频下载服务
│   └── VideoParser.kt          # 视频解析服务
├── ui/
│   └── MainViewModel.kt        # ViewModel
└── util/
    └── LinkParser.kt           # 链接解析工具
```

## 使用说明

### 1. 构建项目

```bash
# 克隆项目（如果从远程仓库）
git clone <repository-url>
cd DouYinDownloader

# 使用 Gradle 构建
./gradlew build

# 安装到设备
./gradlew installDebug
```

### 2. 使用应用

1. 打开应用
2. 在输入框中粘贴抖音分享链接（支持以下格式）：
   - `https://v.douyin.com/xxxxx/`
   - `https://www.douyin.com/video/xxxxx`
   - 包含链接的文本
3. 点击"解析并下载"按钮
4. 等待解析和下载完成
5. 视频将保存到 Downloads 目录

### 3. 权限说明

应用需要以下权限：

- **网络权限**: 用于解析链接和下载视频
- **存储权限**: 用于保存下载的视频文件

Android 10 及以上版本使用应用专属存储，无需额外权限。

## API 说明

应用使用公开的解析接口来获取视频信息。默认使用：

- API 地址: `https://api.douyin.wtf/api`

如需使用自定义 API 服务器，请修改：

```kotlin
// app/src/main/java/com/young/douyindownloader/network/DouyinApi.kt
object DouyinApiClient {
    private const val BASE_URL = "https://your-api-server.com/"
    // ...
}
```

## 关于 MCP Server

本项目还提供了 MCP Server 搭建指南，详细说明请查看 [MCP_SERVER_SETUP.md](MCP_SERVER_SETUP.md)。

MCP Server 可以：
- 作为独立的服务器运行
- 提供 HTTP API 供 Android 应用调用
- 支持更多高级功能（如音频提取、文本识别等）

## 开发环境

- **Android Studio**: Hedgehog | 2023.1.1 或更高版本
- **Gradle**: 8.7
- **Kotlin**: 1.9.24
- **编译 SDK**: 34
- **最低 SDK**: 28 (Android 9.0)
- **目标 SDK**: 34

## 依赖库

主要依赖：

- `androidx.core:core-ktx:1.12.0`
- `com.squareup.retrofit2:retrofit:2.9.0`
- `com.squareup.okhttp3:okhttp:4.12.0`
- `org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3`
- `androidx.lifecycle:lifecycle-viewmodel-ktx:2.7.0`
- `io.coil-kt:coil:2.5.0`

完整依赖列表请查看 `gradle/libs.versions.toml`。

## 注意事项

1. **合规使用**: 
   - 本项目仅供学习研究使用
   - 请遵守抖音服务条款和相关法律法规
   - 禁止用于商业用途

2. **API 稳定性**: 
   - 使用的公开 API 可能不稳定
   - 建议搭建自己的解析服务器（参考 MCP_SERVER_SETUP.md）

3. **存储位置**: 
   - Android 10+ 视频保存在应用专属目录
   - 可通过文件管理器访问：`Android/data/com.young.douyindownloader/files/Download/`

4. **网络请求**: 
   - 需要稳定的网络连接
   - 某些地区可能需要配置代理

## 常见问题

### Q: 解析失败怎么办？

A: 检查以下几点：
- 确认链接格式正确
- 检查网络连接
- 尝试更新 API 地址
- 某些链接可能需要登录才能访问

### Q: 下载的视频在哪里？

A: 
- Android 10+: `内部存储/Android/data/com.young.douyindownloader/files/Download/`
- Android 9 及以下: `内部存储/Download/`

### Q: 可以批量下载吗？

A: 当前版本支持单个视频下载。批量下载功能可以在后续版本中实现。

### Q: 如何连接自己的 MCP Server？

A: 参考 [MCP_SERVER_SETUP.md](MCP_SERVER_SETUP.md) 搭建服务器，然后修改 API 地址即可。

## 许可证

本项目仅供学习研究使用，请遵守相关法律法规。

## 贡献

欢迎提交 Issue 和 Pull Request！

## 免责声明

- 本项目仅供学习和研究使用
- 使用本项目需要遵守抖音服务条款和相关法律法规
- 禁止用于商业用途或侵犯他人权益
- 开发者不承担因使用本项目而产生的任何法律责任


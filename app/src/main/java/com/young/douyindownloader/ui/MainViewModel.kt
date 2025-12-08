package com.young.douyindownloader.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.young.douyindownloader.data.AppDatabase
import com.young.douyindownloader.data.DownloadHistory
import com.young.douyindownloader.data.VideoInfo
import com.young.douyindownloader.service.DownloadService
import com.young.douyindownloader.service.VideoParser
import com.young.douyindownloader.util.LinkParser
import kotlinx.coroutines.launch

/**
 * UI状态
 */
sealed class UiState {
    object Idle : UiState()
    data class Loading(val message: String) : UiState()
    data class VideoInfoLoaded(val videoInfo: VideoInfo) : UiState()
    data class Downloading(val progress: Int, val downloaded: Long, val total: Long) : UiState()
    data class DownloadComplete(val filePath: String, val fileSize: Long) : UiState()
    data class Error(val message: String) : UiState()
}

/**
 * MainViewModel
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {
    
    companion object {
        private const val TAG = "DouYinViewModel"
    }
    
    private val videoParser = VideoParser()
    private var downloadService: DownloadService? = null
    
    private val _uiState = MutableLiveData<UiState>(UiState.Idle)
    val uiState: LiveData<UiState> = _uiState
    
    private val _videoInfo = MutableLiveData<VideoInfo?>()
    val videoInfo: LiveData<VideoInfo?> = _videoInfo
    
    private val _errorMessage = MutableLiveData<String?>()
    val errorMessage: LiveData<String?> = _errorMessage
    
    /**
     * 初始化下载服务
     */
    fun initDownloadService(context: android.content.Context) {
        downloadService = DownloadService(context)
    }
    
    /**
     * 解析并下载视频
     */
    fun parseAndDownload(shareText: String, context: android.content.Context) {
        viewModelScope.launch {
            try {
                // 验证链接
                if (!LinkParser.isValidDouyinLink(shareText)) {
                    _errorMessage.value = "请输入有效的抖音分享链接"
                    _uiState.value = UiState.Error("无效的链接")
                    return@launch
                }
                
                // 解析视频信息
                _uiState.value = UiState.Loading("正在解析链接...")
                val videoInfo = videoParser.parseShareUrl(shareText)
                _videoInfo.value = videoInfo
                _uiState.value = UiState.VideoInfoLoaded(videoInfo)
                
                // 自动开始下载
                downloadVideo(videoInfo, context)
                
            } catch (e: Exception) {
                val errorMsg = e.message ?: "解析失败"
                Log.e(TAG, "解析视频失败, shareText: $shareText", e)
                _errorMessage.value = errorMsg
                _uiState.value = UiState.Error(errorMsg)
            }
        }
    }
    
    /**
     * 解析视频链接，获取视频信息
     */
    fun parseVideo(shareText: String) {
        viewModelScope.launch {
            try {
                // 验证链接
                if (!LinkParser.isValidDouyinLink(shareText)) {
                    _errorMessage.value = "请输入有效的抖音分享链接"
                    _uiState.value = UiState.Error("无效的链接")
                    return@launch
                }
                
                // 解析视频信息
                _uiState.value = UiState.Loading("正在解析链接...")
                val videoInfo = videoParser.parseShareUrl(shareText)
                _videoInfo.value = videoInfo
                _uiState.value = UiState.VideoInfoLoaded(videoInfo)
                
            } catch (e: Exception) {
                val errorMsg = e.message ?: "解析失败"
                Log.e(TAG, "解析视频失败, shareText: $shareText", e)
                _errorMessage.value = errorMsg
                _uiState.value = UiState.Error(errorMsg)
            }
        }
    }
    
    /**
     * 下载视频
     */
    fun downloadVideo(videoInfo: VideoInfo, context: android.content.Context) {
        viewModelScope.launch {
            try {
                val service = downloadService ?: DownloadService(context).also {
                    downloadService = it
                }
                
                var finalFileSize: Long = 0
                val filePath = service.downloadVideo(videoInfo) { downloaded, total ->
                    if (total > 0) {
                        val progress = ((downloaded * 100) / total).toInt()
                        finalFileSize = total
                        // 使用 postValue 可以在后台线程安全地更新 LiveData
                        _uiState.postValue(UiState.Downloading(progress, downloaded, total))
                    } else {
                        // 文件大小未知，只显示已下载大小
                        _uiState.postValue(UiState.Downloading(0, downloaded, -1))
                    }
                }
                
                // 如果文件大小未知，尝试从文件获取
                if (finalFileSize <= 0) {
                    try {
                        val file = java.io.File(filePath)
                        if (file.exists() && file.isFile) {
                            finalFileSize = file.length()
                        } else {
                            // Android 10+ 可能返回的是相对路径，尝试从 MediaStore 获取
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                                // 如果路径不是绝对路径，可能无法直接获取，保持 -1
                                finalFileSize = -1
                            } else {
                                finalFileSize = -1
                            }
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "无法获取文件大小: $filePath", e)
                        finalFileSize = -1 // 标记为未知
                    }
                }
                
                _uiState.value = UiState.DownloadComplete(filePath, finalFileSize)
                
                // 保存下载历史到数据库
                try {
                    val database = AppDatabase.getDatabase(context)
                    val history = DownloadHistory(
                        videoId = videoInfo.videoId,
                        title = videoInfo.title,
                        author = videoInfo.author,
                        coverUrl = videoInfo.coverUrl,
                        filePath = filePath,
                        fileSize = finalFileSize,
                        contentType = "VIDEO",
                        downloadTime = System.currentTimeMillis()
                    )
                    database.downloadHistoryDao().insertHistory(history)
                    Log.d(TAG, "下载历史已保存: ${videoInfo.title}, 文件大小: $finalFileSize")
                } catch (e: Exception) {
                    Log.e(TAG, "保存下载历史失败", e)
                    // 保存历史失败不影响下载成功状态
                }
                
            } catch (e: Exception) {
                val errorMsg = e.message ?: "下载失败"
                Log.e(TAG, "下载视频失败, videoId: ${videoInfo.videoId}, downloadUrl: ${videoInfo.downloadUrl}", e)
                _errorMessage.value = errorMsg
                _uiState.value = UiState.Error(errorMsg)
            }
        }
    }
    
    /**
     * 清除错误消息
     */
    fun clearError() {
        _errorMessage.value = null
        if (_uiState.value is UiState.Error) {
            _uiState.value = UiState.Idle
        }
    }
}


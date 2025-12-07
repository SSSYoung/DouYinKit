package com.young.douyindownloader.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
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
    data class Downloading(val progress: Int) : UiState()
    data class DownloadComplete(val filePath: String) : UiState()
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
                
                val filePath = service.downloadVideo(videoInfo) { downloaded, total ->
                    if (total > 0) {
                        val progress = ((downloaded * 100) / total).toInt()
                        // 使用 postValue 可以在后台线程安全地更新 LiveData
                        _uiState.postValue(UiState.Downloading(progress))
                    }
                }
                
                _uiState.value = UiState.DownloadComplete(filePath)
                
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


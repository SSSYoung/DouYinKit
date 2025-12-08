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
import com.young.douyindownloader.service.AudioExtractService
import com.young.douyindownloader.service.VideoParser
import com.young.douyindownloader.util.LinkParser
import kotlinx.coroutines.launch

/**
 * 音频提取 UI 状态
 */
sealed class AudioExtractState {
    object Idle : AudioExtractState()
    data class Loading(val message: String) : AudioExtractState()
    data class VideoInfoLoaded(val videoInfo: VideoInfo) : AudioExtractState()
    data class Extracting(val progress: Int, val extracted: Long, val total: Long) : AudioExtractState()
    data class ExtractComplete(val filePath: String, val fileSize: Long) : AudioExtractState()
    data class Error(val message: String) : AudioExtractState()
}

/**
 * 音频提取 ViewModel
 */
class AudioExtractViewModel(application: Application) : AndroidViewModel(application) {
    
    companion object {
        private const val TAG = "AudioExtractViewModel"
    }
    
    private val videoParser = VideoParser()
    private var audioExtractService: AudioExtractService? = null
    
    private val _uiState = MutableLiveData<AudioExtractState>(AudioExtractState.Idle)
    val uiState: LiveData<AudioExtractState> = _uiState
    
    private val _videoInfo = MutableLiveData<VideoInfo?>()
    val videoInfo: LiveData<VideoInfo?> = _videoInfo
    
    private val _errorMessage = MutableLiveData<String?>()
    val errorMessage: LiveData<String?> = _errorMessage
    
    /**
     * 初始化音频提取服务
     */
    fun initAudioExtractService(context: android.content.Context) {
        audioExtractService = AudioExtractService(context)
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
                    _uiState.value = AudioExtractState.Error("无效的链接")
                    return@launch
                }
                
                // 解析视频信息
                _uiState.value = AudioExtractState.Loading("正在解析链接...")
                val videoInfo = videoParser.parseShareUrl(shareText)
                _videoInfo.value = videoInfo
                _uiState.value = AudioExtractState.VideoInfoLoaded(videoInfo)
                
            } catch (e: Exception) {
                val errorMsg = e.message ?: "解析失败"
                Log.e(TAG, "解析视频失败, shareText: $shareText", e)
                _errorMessage.value = errorMsg
                _uiState.value = AudioExtractState.Error(errorMsg)
            }
        }
    }
    
    /**
     * 提取音频
     * @param videoInfo 视频信息
     * @param videoFilePath 视频文件路径（如果视频已下载，可以直接从本地文件提取）
     */
    fun extractAudio(videoInfo: VideoInfo, context: android.content.Context, videoFilePath: String? = null) {
        viewModelScope.launch {
            try {
                val service = audioExtractService ?: AudioExtractService(context).also {
                    audioExtractService = it
                }
                
                var finalFileSize: Long = 0
                val audioFilePath = if (videoFilePath != null && java.io.File(videoFilePath).exists()) {
                    // 从本地视频文件提取音频
                    service.extractAudioFromFile(videoFilePath, videoInfo) { extracted, total ->
                        if (total > 0) {
                            val progress = ((extracted * 100) / total).toInt()
                            finalFileSize = total
                            _uiState.postValue(AudioExtractState.Extracting(progress, extracted, total))
                        } else {
                            _uiState.postValue(AudioExtractState.Extracting(0, extracted, -1))
                        }
                    }
                } else {
                    // 从视频 URL 下载并提取音频
                    service.extractAudioFromUrl(videoInfo) { extracted, total ->
                        if (total > 0) {
                            val progress = ((extracted * 100) / total).toInt()
                            finalFileSize = total
                            _uiState.postValue(AudioExtractState.Extracting(progress, extracted, total))
                        } else {
                            _uiState.postValue(AudioExtractState.Extracting(0, extracted, -1))
                        }
                    }
                }
                
                // 如果文件大小未知，尝试从文件获取
                if (finalFileSize <= 0) {
                    try {
                        val file = java.io.File(audioFilePath)
                        if (file.exists() && file.isFile) {
                            finalFileSize = file.length()
                        } else {
                            // Android 10+ 可能返回的是相对路径
                            finalFileSize = -1
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "无法获取文件大小: $audioFilePath", e)
                        finalFileSize = -1
                    }
                }
                
                _uiState.value = AudioExtractState.ExtractComplete(audioFilePath, finalFileSize)
                
                // 保存音频提取历史到数据库
                try {
                    val database = AppDatabase.getDatabase(context)
                    val history = DownloadHistory(
                        videoId = videoInfo.videoId,
                        title = videoInfo.title,
                        author = videoInfo.author,
                        coverUrl = videoInfo.coverUrl,
                        filePath = audioFilePath,
                        fileSize = finalFileSize,
                        contentType = "AUDIO",
                        downloadTime = System.currentTimeMillis()
                    )
                    database.downloadHistoryDao().insertHistory(history)
                    Log.d(TAG, "音频提取历史已保存: ${videoInfo.title}, 文件大小: $finalFileSize")
                } catch (e: Exception) {
                    Log.e(TAG, "保存音频提取历史失败", e)
                    // 保存历史失败不影响提取成功状态
                }
                
            } catch (e: Exception) {
                val errorMsg = e.message ?: "提取音频失败"
                Log.e(TAG, "提取音频失败, videoId: ${videoInfo.videoId}", e)
                _errorMessage.value = errorMsg
                _uiState.value = AudioExtractState.Error(errorMsg)
            }
        }
    }
    
    /**
     * 清除错误消息
     */
    fun clearError() {
        _errorMessage.value = null
        if (_uiState.value is AudioExtractState.Error) {
            _uiState.value = AudioExtractState.Idle
        }
    }
}


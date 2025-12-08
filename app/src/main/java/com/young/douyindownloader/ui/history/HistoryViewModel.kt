package com.young.douyindownloader.ui.history

import android.app.Application
import android.content.ContentUris
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.young.douyindownloader.data.AppDatabase
import com.young.douyindownloader.data.DownloadHistory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.io.File

/**
 * 下载历史 ViewModel
 */
class HistoryViewModel(application: Application) : AndroidViewModel(application) {
    
    private val database = AppDatabase.getDatabase(application)
    private val historyDao = database.downloadHistoryDao()
    private val context = application.applicationContext
    
    /**
     * 获取所有下载历史（只显示文件存在的记录）
     */
    val allHistory: Flow<List<DownloadHistory>> = historyDao.getAllHistory()
        .map { historyList ->
            // 过滤掉文件不存在的记录
            historyList.filter { history ->
                isFileExists(history.filePath)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
    
    /**
     * 检查文件是否存在
     * 兼容 Android 10+ 的 MediaStore 和旧版本的文件系统
     */
    private fun isFileExists(filePath: String): Boolean {
        return try {
            if (filePath.isEmpty()) {
                return false
            }
            
            // 尝试作为绝对路径检查（适用于 Android 9 及以下）
            val file = File(filePath)
            if (file.exists() && file.isFile) {
                return true
            }
            
            // Android 10+ 需要通过 MediaStore 检查
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // 如果路径是相对路径（如 "Movies/DouYinVideos/xxx.mp4"）
                // 或者绝对路径检查失败，尝试通过文件名在 MediaStore 中查找
                val fileName = filePath.substringAfterLast("/")
                if (fileName.isNotEmpty() && fileName.endsWith(".mp4")) {
                    val projection = arrayOf(MediaStore.Video.Media._ID)
                    val selection = "${MediaStore.Video.Media.DISPLAY_NAME} = ? AND ${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?"
                    val selectionArgs = arrayOf(
                        fileName,
                        "%DouYinVideos%"
                    )
                    
                    context.contentResolver.query(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        projection,
                        selection,
                        selectionArgs,
                        null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            return true
                        }
                    }
                }
            }
            
            false
        } catch (e: Exception) {
            // 检查失败时，为了用户体验，返回 true（显示记录）
            // 这样即使检查出错，用户也能看到历史记录
            // 但会在实际访问时发现文件不存在
            true
        }
    }
    
    /**
     * 清理不存在的文件对应的历史记录
     */
    suspend fun cleanupMissingFiles() {
        // 获取所有历史记录（使用 first() 获取当前值）
        val allHistoryList = historyDao.getAllHistory().first()
        val missingFiles = allHistoryList.filter { history ->
            !isFileExists(history.filePath)
        }
        
        // 删除文件不存在的历史记录
        missingFiles.forEach { history ->
            historyDao.deleteHistory(history)
        }
    }
}


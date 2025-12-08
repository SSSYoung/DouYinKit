package com.young.douyindownloader.service

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.young.douyindownloader.data.VideoInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/**
 * 视频下载服务
 * 将视频保存到相册可访问的路径
 */
class DownloadService(private val context: Context) {
    
    companion object {
        private const val TAG = "DouYinDownload"
    }
    
    private val client = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
    
    // 模拟移动端User-Agent
    private val userAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_2 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) EdgiOS/121.0.2277.107 Version/17.0 Mobile/15E148 Safari/604.1"
    
    /**
     * 下载视频
     * @param videoInfo 视频信息
     * @param progressCallback 进度回调 (已下载字节数, 总字节数)
     * @return 保存的文件URI（用于显示）
     */
    suspend fun downloadVideo(
        videoInfo: VideoInfo,
        progressCallback: (Long, Long) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(videoInfo.downloadUrl)
            .header("User-Agent", userAgent)
            .build()
        
        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            val errorMsg = "下载失败: HTTP ${response.code}, URL: ${videoInfo.downloadUrl}"
            Log.e(TAG, errorMsg)
            throw Exception("下载失败: ${response.code}")
        }
        
        val body = response.body ?: run {
            val errorMsg = "响应体为空, URL: ${videoInfo.downloadUrl}"
            Log.e(TAG, errorMsg)
            throw Exception("响应体为空")
        }
        val totalSize = body.contentLength() // 可能为 -1 如果服务器未提供 Content-Length
        
        // 生成文件名
        val fileName = "${videoInfo.videoId}.mp4"
        
        val fileUri: Uri
        val outputStream: OutputStream
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10+ 使用 MediaStore API
            val contentValues = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/DouYinVideos")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            
            fileUri = context.contentResolver.insert(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                contentValues
            ) ?: run {
                val errorMsg = "无法创建视频文件, fileName: $fileName"
                Log.e(TAG, errorMsg)
                throw Exception("无法创建视频文件")
            }
            
            outputStream = context.contentResolver.openOutputStream(fileUri)
                ?: run {
                    val errorMsg = "无法打开输出流, fileUri: $fileUri"
                    Log.e(TAG, errorMsg)
                    throw Exception("无法打开输出流")
                }
            
            // 下载文件
            try {
                outputStream.use { output ->
                    val buffer = ByteArray(8192)
                    var downloaded: Long = 0
                    var bytesRead: Int
                    
                    body.byteStream().use { input ->
                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                            downloaded += bytesRead
                            progressCallback(downloaded, totalSize)
                        }
                    }
                }
            } catch (e: Exception) {
                val errorMsg = "写入文件失败, fileUri: $fileUri, fileName: $fileName"
                Log.e(TAG, errorMsg, e)
                throw Exception("写入文件失败: ${e.message}")
            }
            
            // 标记文件为已完成
            contentValues.clear()
            contentValues.put(MediaStore.Video.Media.IS_PENDING, 0)
            context.contentResolver.update(fileUri, contentValues, null, null)
            
        } else {
            // Android 9 及以下使用公共目录
            val moviesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            val douyinDir = File(moviesDir, "DouYinVideos")
            if (!douyinDir.exists()) {
                douyinDir.mkdirs()
            }
            
            // 如果文件已存在，添加序号
            var finalFile = File(douyinDir, fileName)
            var counter = 1
            while (finalFile.exists()) {
                val nameWithoutExt = videoInfo.videoId
                finalFile = File(douyinDir, "${nameWithoutExt}_$counter.mp4")
                counter++
            }
            
            // 下载文件
            try {
                FileOutputStream(finalFile).use { output ->
                    val buffer = ByteArray(8192)
                    var downloaded: Long = 0
                    var bytesRead: Int
                    
                    body.byteStream().use { input ->
                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                            downloaded += bytesRead
                            progressCallback(downloaded, totalSize)
                        }
                    }
                }
            } catch (e: Exception) {
                val errorMsg = "写入文件失败, filePath: ${finalFile.absolutePath}, fileName: $fileName"
                Log.e(TAG, errorMsg, e)
                throw Exception("写入文件失败: ${e.message}")
            }
            
            // 通知媒体库更新
            android.media.MediaScannerConnection.scanFile(
                context,
                arrayOf(finalFile.absolutePath),
                arrayOf("video/mp4"),
                null
            )
            
            fileUri = Uri.fromFile(finalFile)
        }
        
        // 返回文件路径用于显示
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // 尝试获取实际路径
            val projection = arrayOf(MediaStore.Video.Media.DATA)
            context.contentResolver.query(fileUri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val columnIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATA)
                    return@withContext cursor.getString(columnIndex)
                }
            }
            return@withContext "Movies/DouYinVideos/$fileName"
        } else {
            return@withContext fileUri.path ?: "Movies/DouYinVideos/$fileName"
        }
    }
    
    /**
     * 获取默认下载目录路径（用于显示）
     */
    fun getDefaultDownloadPath(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "Movies/DouYinVideos"
        } else {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
                .resolve("DouYinVideos").absolutePath
        }
    }
}


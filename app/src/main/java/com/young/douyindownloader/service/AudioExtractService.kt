package com.young.douyindownloader.service

import android.content.ContentValues
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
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

/**
 * 音频提取服务
 * 使用 MediaExtractor + MediaMuxer 从视频中提取音频
 */
class AudioExtractService(private val context: Context) {
    
    companion object {
        private const val TAG = "AudioExtractService"
    }
    
    private val client = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
    
    // 模拟移动端User-Agent
    private val userAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_2 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) EdgiOS/121.0.2277.107 Version/17.0 Mobile/15E148 Safari/604.1"
    
    /**
     * 从视频 URL 下载并提取音频
     */
    suspend fun extractAudioFromUrl(
        videoInfo: VideoInfo,
        progressCallback: (Long, Long) -> Unit
    ): String = withContext(Dispatchers.IO) {
        // 1. 先下载视频到临时文件
        val tempVideoFile = File(context.cacheDir, "temp_${videoInfo.videoId}.mp4")
        try {
            val request = Request.Builder()
                .url(videoInfo.downloadUrl)
                .header("User-Agent", userAgent)
                .build()
            
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                throw Exception("下载视频失败: ${response.code}")
            }
            
            val body = response.body ?: throw Exception("响应体为空")
            val totalSize = body.contentLength()
            
            // 下载到临时文件
            FileOutputStream(tempVideoFile).use { output ->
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
            
            // 2. 从临时文件提取音频
            val audioFilePath = extractAudioFromFile(tempVideoFile.absolutePath, videoInfo) { extracted, total ->
                // 音频提取进度基于视频文件大小
                progressCallback(extracted, total)
            }
            
            // 3. 删除临时视频文件
            tempVideoFile.delete()
            
            audioFilePath
        } catch (e: Exception) {
            // 确保临时文件被删除
            if (tempVideoFile.exists()) {
                tempVideoFile.delete()
            }
            throw e
        }
    }
    
    /**
     * 从本地视频文件提取音频
     */
    suspend fun extractAudioFromFile(
        videoFilePath: String,
        videoInfo: VideoInfo,
        progressCallback: (Long, Long) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var audioTrackIndex = -1
        var muxerAudioTrackIndex = -1
        
        try {
            // 1. 打开视频文件
            extractor.setDataSource(videoFilePath)
            val trackCount = extractor.trackCount
            
            // 2. 找到音频轨道
            for (i in 0 until trackCount) {
                val format = extractor.getTrackFormat(i)
                val mimeType = format.getString(MediaFormat.KEY_MIME) ?: continue
                
                if (mimeType.startsWith("audio/")) {
                    audioTrackIndex = i
                    Log.d(TAG, "找到音频轨道: $i, mimeType: $mimeType")
                    break
                }
            }
            
            if (audioTrackIndex == -1) {
                throw Exception("视频文件中没有找到音频轨道")
            }
            
            // 3. 选择音频轨道
            extractor.selectTrack(audioTrackIndex)
            val audioFormat = extractor.getTrackFormat(audioTrackIndex)
            
            // 4. 创建音频文件
            val fileName = "${videoInfo.videoId}.m4a"
            val audioFilePath: String
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Android 10+ 使用 MediaStore API
                val contentValues = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
                    put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/DouYinAudios")
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                
                val audioFileUri = context.contentResolver.insert(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    contentValues
                ) ?: throw Exception("无法创建音频文件")
                
                val outputStream = context.contentResolver.openOutputStream(audioFileUri)
                    ?: throw Exception("无法打开输出流")
                
                // 使用临时文件进行提取，然后写入 MediaStore
                val tempAudioFile = File(context.cacheDir, "temp_$fileName")
                try {
                    muxer = MediaMuxer(tempAudioFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                    muxerAudioTrackIndex = muxer.addTrack(audioFormat)
                    muxer.start()
                    
                    // 提取音频数据
                    val buffer = ByteArray(64 * 1024) // 64KB buffer
                    val byteBuffer = java.nio.ByteBuffer.wrap(buffer)
                    val bufferInfo = android.media.MediaCodec.BufferInfo()
                    var extracted: Long = 0
                    val videoFile = File(videoFilePath)
                    val totalSize = if (videoFile.exists()) videoFile.length() else -1
                    
                    while (true) {
                        byteBuffer.clear()
                        val sampleSize = extractor.readSampleData(byteBuffer, 0)
                        if (sampleSize < 0) {
                            break
                        }
                        
                        bufferInfo.offset = 0
                        bufferInfo.size = sampleSize
                        bufferInfo.presentationTimeUs = extractor.sampleTime
                        bufferInfo.flags = extractor.sampleFlags
                        
                        byteBuffer.position(0)
                        byteBuffer.limit(sampleSize)
                        muxer.writeSampleData(muxerAudioTrackIndex, byteBuffer, bufferInfo)
                        extractor.advance()
                        
                        extracted += sampleSize
                        if (totalSize > 0) {
                            progressCallback(extracted, totalSize)
                        }
                    }
                    
                    muxer.stop()
                    muxer.release()
                    muxer = null
                    
                    // 将临时文件内容写入 MediaStore
                    outputStream.use { output ->
                        tempAudioFile.inputStream().use { input ->
                            input.copyTo(output)
                        }
                    }
                    
                    // 标记文件为已完成
                    contentValues.clear()
                    contentValues.put(MediaStore.Audio.Media.IS_PENDING, 0)
                    context.contentResolver.update(audioFileUri, contentValues, null, null)
                    
                    // 删除临时文件
                    tempAudioFile.delete()
                    
                    // 获取实际路径
                    val projection = arrayOf(MediaStore.Audio.Media.DATA)
                    audioFilePath = context.contentResolver.query(audioFileUri, projection, null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val columnIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                            cursor.getString(columnIndex)
                        } else {
                            "Music/DouYinAudios/$fileName"
                        }
                    } ?: "Music/DouYinAudios/$fileName"
                } finally {
                    outputStream.close()
                    if (tempAudioFile.exists()) {
                        tempAudioFile.delete()
                    }
                }
            } else {
                // Android 9 及以下使用公共目录
                val musicDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
                val douyinAudioDir = File(musicDir, "DouYinAudios")
                if (!douyinAudioDir.exists()) {
                    douyinAudioDir.mkdirs()
                }
                
                // 如果文件已存在，添加序号
                var finalAudioFile = File(douyinAudioDir, fileName)
                var counter = 1
                while (finalAudioFile.exists()) {
                    val nameWithoutExt = videoInfo.videoId
                    finalAudioFile = File(douyinAudioDir, "${nameWithoutExt}_$counter.m4a")
                    counter++
                }
                
                muxer = MediaMuxer(finalAudioFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                muxerAudioTrackIndex = muxer.addTrack(audioFormat)
                muxer.start()
                
                // 提取音频数据
                val buffer = ByteArray(64 * 1024) // 64KB buffer
                val byteBuffer = java.nio.ByteBuffer.wrap(buffer)
                val bufferInfo = android.media.MediaCodec.BufferInfo()
                var extracted: Long = 0
                val videoFile = File(videoFilePath)
                val totalSize = if (videoFile.exists()) videoFile.length() else -1
                
                while (true) {
                    byteBuffer.clear()
                    val sampleSize = extractor.readSampleData(byteBuffer, 0)
                    if (sampleSize < 0) {
                        break
                    }
                    
                    bufferInfo.offset = 0
                    bufferInfo.size = sampleSize
                    bufferInfo.presentationTimeUs = extractor.sampleTime
                    bufferInfo.flags = extractor.sampleFlags
                    
                    byteBuffer.position(0)
                    byteBuffer.limit(sampleSize)
                    muxer.writeSampleData(muxerAudioTrackIndex, byteBuffer, bufferInfo)
                    extractor.advance()
                    
                    extracted += sampleSize
                    if (totalSize > 0) {
                        progressCallback(extracted, totalSize)
                    }
                }
                
                muxer.stop()
                muxer.release()
                muxer = null
                
                // 通知媒体库更新
                android.media.MediaScannerConnection.scanFile(
                    context,
                    arrayOf(finalAudioFile.absolutePath),
                    arrayOf("audio/mp4"),
                    null
                )
                
                audioFilePath = finalAudioFile.absolutePath
            }
            
            Log.d(TAG, "音频提取成功: $audioFilePath")
            
            audioFilePath
            
        } catch (e: Exception) {
            Log.e(TAG, "提取音频失败", e)
            throw Exception("提取音频失败: ${e.message}")
        } finally {
            extractor.release()
            muxer?.release()
        }
    }
}


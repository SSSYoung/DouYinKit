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
import java.io.InputStream
import com.coremedia.iso.IsoFile
import com.coremedia.iso.boxes.MovieBox
import com.coremedia.iso.boxes.UserDataBox
import com.coremedia.iso.boxes.MetaBox
import com.coremedia.iso.boxes.apple.AppleItemListBox
import com.coremedia.iso.boxes.apple.AppleCoverBox
import com.googlecode.mp4parser.util.Path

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
            
            // 5. 添加封面图片（如果有封面URL）
            if (videoInfo.coverUrl.isNotEmpty()) {
                try {
                    addCoverImageToAudio(audioFilePath, videoInfo.coverUrl)
                    Log.d(TAG, "封面图片已添加到音频文件")
                } catch (e: Exception) {
                    Log.w(TAG, "添加封面图片失败，但不影响音频文件: ${e.message}")
                    // 封面添加失败不影响音频提取成功
                }
            }
            
            audioFilePath
            
        } catch (e: Exception) {
            Log.e(TAG, "提取音频失败", e)
            throw Exception("提取音频失败: ${e.message}")
        } finally {
            extractor.release()
            muxer?.release()
        }
    }
    
    /**
     * 下载封面图片并添加到音频文件
     * @param audioFilePath 音频文件路径
     * @param coverUrl 封面图片URL
     */
    private suspend fun addCoverImageToAudio(
        audioFilePath: String,
        coverUrl: String
    ) = withContext(Dispatchers.IO) {
        try {
            // 1. 下载封面图片到临时文件
            val tempCoverFile = File(context.cacheDir, "temp_cover_${System.currentTimeMillis()}.jpg")
            try {
                val request = Request.Builder()
                    .url(coverUrl)
                    .header("User-Agent", userAgent)
                    .build()
                
                val response = client.newCall(request).execute()
                if (!response.isSuccessful) {
                    throw Exception("下载封面图片失败: ${response.code}")
                }
                
                val body = response.body ?: throw Exception("封面图片响应体为空")
                FileOutputStream(tempCoverFile).use { output ->
                    body.byteStream().use { input ->
                        input.copyTo(output)
                    }
                }
                
                // 2. 读取封面图片字节
                val coverImageBytes = tempCoverFile.readBytes()
                
                // 3. 使用 mp4parser 添加封面到音频文件
                val audioFile = File(audioFilePath)
                if (!audioFile.exists()) {
                    throw Exception("音频文件不存在: $audioFilePath")
                }
                
                // 创建临时文件用于写入
                val tempAudioFile = File(context.cacheDir, "temp_audio_${System.currentTimeMillis()}.m4a")
                try {
                    // 复制原文件到临时文件
                    audioFile.inputStream().use { input ->
                        tempAudioFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                    
                    // 使用 IsoFile 打开并修改
                    val isoFile = IsoFile(tempAudioFile.absolutePath)
                    
                    // 获取 MovieBox
                    val moovBox = Path.getPath(isoFile, "/moov[0]") as? MovieBox
                        ?: throw Exception("无法找到 MovieBox")
                    
                    // 获取或创建 UserDataBox
                    var udtaBox = Path.getPath(isoFile, "/moov[0]/udta[0]") as? UserDataBox
                    if (udtaBox == null) {
                        udtaBox = UserDataBox()
                        moovBox.addBox(udtaBox)
                    }
                    
                    // 获取或创建 MetaBox
                    var metaBox = Path.getPath(isoFile, "/moov[0]/udta[0]/meta[0]") as? MetaBox
                    if (metaBox == null) {
                        metaBox = MetaBox()
                        udtaBox.addBox(metaBox)
                    }
                    
                    // 获取或创建 AppleItemListBox（直接位于 MetaBox 下）
                    var appleItemListBox = metaBox.boxes.firstOrNull { it is AppleItemListBox } as? AppleItemListBox
                    if (appleItemListBox == null) {
                        appleItemListBox = AppleItemListBox()
                        metaBox.addBox(appleItemListBox)
                    }
                    
                    // 移除旧的封面盒子（如果存在）
                    val existingCoverBoxes = appleItemListBox.boxes.filterIsInstance<AppleCoverBox>()
                    existingCoverBoxes.forEach { appleItemListBox.boxes.remove(it) }
                    
                    // 创建新的封面盒子
                    val coverBox = AppleCoverBox()
                    coverBox.data = coverImageBytes
                    appleItemListBox.addBox(coverBox)
                    
                    // 保存修改后的文件
                    // 注意：mp4parser 需要先关闭 IsoFile，然后复制文件
                    isoFile.close()
                    
                    // 将修改后的临时文件复制回原文件
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        // Android 10+ 需要特殊处理 MediaStore 文件
                        // 通过 Uri 写入
                        val projection = arrayOf(MediaStore.Audio.Media._ID)
                        val selection = "${MediaStore.Audio.Media.DATA} = ?"
                        val selectionArgs = arrayOf(audioFilePath)
                        
                        context.contentResolver.query(
                            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                            projection,
                            selection,
                            selectionArgs,
                            null
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                                val id = cursor.getLong(idIndex)
                                val uri = android.content.ContentUris.withAppendedId(
                                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                                    id
                                )
                                
                                // 写入修改后的文件
                                context.contentResolver.openOutputStream(uri, "wt")?.use { output ->
                                    tempAudioFile.inputStream().use { input ->
                                        input.copyTo(output)
                                    }
                                }
                            }
                        }
                    } else {
                        // Android 9 及以下直接复制文件
                        tempAudioFile.copyTo(audioFile, overwrite = true)
                    }
                    
                    Log.d(TAG, "封面图片已成功添加到音频文件")
                } finally {
                    // 清理临时文件
                    if (tempAudioFile.exists()) {
                        tempAudioFile.delete()
                    }
                }
            } finally {
                // 清理临时封面文件
                if (tempCoverFile.exists()) {
                    tempCoverFile.delete()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "添加封面图片失败: $coverUrl", e)
            throw e
        }
    }
}


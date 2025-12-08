package com.young.douyindownloader.util

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import java.io.File

/**
 * 视频播放工具类
 */
object VideoPlayerUtil {
    
    private const val TAG = "VideoPlayerUtil"
    
    /**
     * 根据文件路径获取视频 Uri
     * 兼容 Android 10+ 的 MediaStore 和旧版本的文件系统
     */
    fun getVideoUri(context: Context, filePath: String): Uri? {
        return try {
            if (filePath.isEmpty()) {
                Log.w(TAG, "文件路径为空")
                return null
            }
            
            val file = File(filePath)
            if (!file.exists() || !file.isFile) {
                Log.w(TAG, "文件不存在: $filePath")
                return null
            }
            
            // Android 10+ 必须使用 MediaStore 获取 content:// Uri
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val fileName = filePath.substringAfterLast("/")
                Log.d(TAG, "Android 10+, 通过 MediaStore 查找文件: $fileName")
                
                if (fileName.isNotEmpty() && fileName.endsWith(".mp4")) {
                    // 方法1: 通过文件名和路径查询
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
                            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                            val id = cursor.getLong(idIndex)
                            val uri = ContentUris.withAppendedId(
                                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                                id
                            )
                            Log.d(TAG, "通过 MediaStore 找到文件 Uri: $uri")
                            return uri
                        }
                    }
                    
                    // 方法2: 如果方法1失败，尝试通过 DATA 字段查询（需要权限）
                    try {
                        val projection2 = arrayOf(MediaStore.Video.Media._ID, MediaStore.Video.Media.DATA)
                        val selection2 = "${MediaStore.Video.Media.DATA} = ?"
                        val selectionArgs2 = arrayOf(filePath)
                        
                        context.contentResolver.query(
                            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                            projection2,
                            selection2,
                            selectionArgs2,
                            null
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                                val id = cursor.getLong(idIndex)
                                val uri = ContentUris.withAppendedId(
                                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                                    id
                                )
                                Log.d(TAG, "通过 DATA 字段找到文件 Uri: $uri")
                                return uri
                            }
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "通过 DATA 字段查询失败（可能需要权限）", e)
                    }
                    
                    Log.w(TAG, "无法通过 MediaStore 找到文件: $fileName")
                }
            } else {
                // Android 9 及以下可以使用 file:// Uri
                val uri = Uri.fromFile(file)
                Log.d(TAG, "Android 9 及以下，使用 file:// Uri: $uri")
                return uri
            }
            
            null
        } catch (e: Exception) {
            Log.e(TAG, "获取视频 Uri 失败: $filePath", e)
            null
        }
    }
    
    /**
     * 播放视频
     * @param context 上下文
     * @param filePath 视频文件路径
     */
    fun playVideo(context: Context, filePath: String) {
        Log.d(TAG, "playVideo: $filePath")
        try {
            val uri = getVideoUri(context, filePath)
            if (uri == null) {
                Log.e(TAG, "无法获取视频 Uri")
                Toast.makeText(
                    context,
                    "无法找到视频文件",
                    Toast.LENGTH_SHORT
                ).show()
                return
            }
            
            Log.d(TAG, "获取到视频 Uri: $uri")
            
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "video/*")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            
            // 使用选择器让用户选择播放器
            val chooser = Intent.createChooser(intent, "选择播放器")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            
            // 检查是否有可用的 Activity（检查 chooser 而不是 intent）
            if (chooser.resolveActivity(context.packageManager) != null) {
                Log.d(TAG, "启动播放器选择器")
                context.startActivity(chooser)
            } else {
                Log.e(TAG, "未找到可用的视频播放器")
                Toast.makeText(
                    context,
                    "未找到可用的视频播放器",
                    Toast.LENGTH_SHORT
                ).show()
            }
        } catch (e: Exception) {
            Log.e(TAG, "播放视频失败: $filePath", e)
            Toast.makeText(
                context,
                "播放视频失败: ${e.message}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}


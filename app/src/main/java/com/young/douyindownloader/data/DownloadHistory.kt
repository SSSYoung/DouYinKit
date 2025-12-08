package com.young.douyindownloader.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 下载历史实体
 */
@Entity(tableName = "download_history")
data class DownloadHistory(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val videoId: String,
    val title: String,
    val author: String,
    val coverUrl: String,
    val filePath: String,
    val fileSize: Long = 0,
    val contentType: String = "VIDEO", // "VIDEO" 或 "AUDIO"
    val downloadTime: Long = System.currentTimeMillis()
)


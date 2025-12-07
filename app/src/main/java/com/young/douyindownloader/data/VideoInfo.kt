package com.young.douyindownloader.data

/**
 * 视频信息数据类
 */
data class VideoInfo(
    val videoId: String,
    val title: String,
    val downloadUrl: String,
    val coverUrl: String = "",
    val author: String = "",
    val description: String = ""
)


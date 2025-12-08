package com.young.douyindownloader.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.OnConflictStrategy
import kotlinx.coroutines.flow.Flow

/**
 * 下载历史数据访问对象
 */
@Dao
interface DownloadHistoryDao {
    
    /**
     * 查询所有下载历史，按下载时间倒序排列
     */
    @Query("SELECT * FROM download_history ORDER BY downloadTime DESC")
    fun getAllHistory(): Flow<List<DownloadHistory>>
    
    /**
     * 插入下载历史记录
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(history: DownloadHistory)
    
    /**
     * 根据 videoId 查询历史记录
     */
    @Query("SELECT * FROM download_history WHERE videoId = :videoId LIMIT 1")
    suspend fun getHistoryByVideoId(videoId: String): DownloadHistory?
    
    /**
     * 删除历史记录
     */
    @Delete
    suspend fun deleteHistory(history: DownloadHistory)
    
    /**
     * 删除所有历史记录
     */
    @Query("DELETE FROM download_history")
    suspend fun deleteAllHistory()
}


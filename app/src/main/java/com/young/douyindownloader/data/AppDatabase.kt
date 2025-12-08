package com.young.douyindownloader.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * 应用数据库
 */
@Database(
    entities = [DownloadHistory::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    
    abstract fun downloadHistoryDao(): DownloadHistoryDao
    
    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null
        
        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "douyin_download_database"
                )
                    .fallbackToDestructiveMigration() // 开发阶段：数据库结构变化时删除旧数据
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}


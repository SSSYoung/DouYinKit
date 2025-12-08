package com.young.douyindownloader.ui.history

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.young.douyindownloader.data.DownloadHistory
import com.young.douyindownloader.databinding.ItemHistoryBinding

/**
 * 下载历史列表适配器
 */
class HistoryAdapter(
    private val onItemClick: (DownloadHistory) -> Unit
) : ListAdapter<DownloadHistory, HistoryAdapter.HistoryViewHolder>(HistoryDiffCallback()) {
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryViewHolder {
        val binding = ItemHistoryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return HistoryViewHolder(binding, onItemClick)
    }
    
    override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
        holder.bind(getItem(position))
    }
    
    class HistoryViewHolder(
        private val binding: ItemHistoryBinding,
        private val onItemClick: (DownloadHistory) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {
        
        fun bind(history: DownloadHistory) {
            binding.tvTitle.text = history.title
            binding.tvAuthor.text = history.author
            
            // 格式化并显示文件大小
            binding.tvFileSize.text = formatFileSize(history.fileSize)
            
            // 显示类型角标
            when (history.contentType) {
                "AUDIO" -> {
                    binding.tvTypeBadge.text = "音频"
                    binding.tvTypeBadge.setBackgroundResource(com.young.douyindownloader.R.drawable.bg_badge_audio)
                }
                "VIDEO" -> {
                    binding.tvTypeBadge.text = "视频"
                    binding.tvTypeBadge.setBackgroundResource(com.young.douyindownloader.R.drawable.bg_badge_video)
                }
                else -> {
                    // 默认为视频
                    binding.tvTypeBadge.text = "视频"
                    binding.tvTypeBadge.setBackgroundResource(com.young.douyindownloader.R.drawable.bg_badge_video)
                }
            }
            binding.tvTypeBadge.visibility = android.view.View.VISIBLE
            
            // 加载封面图片
            if (history.coverUrl.isNotEmpty()) {
                binding.ivCover.load(history.coverUrl) {
                    placeholder(android.R.drawable.ic_menu_gallery)
                    error(android.R.drawable.ic_menu_report_image)
                }
            } else {
                binding.ivCover.setImageResource(android.R.drawable.ic_menu_gallery)
            }
            
            // 设置点击事件
            binding.root.setOnClickListener {
                onItemClick(history)
            }
        }
        
        /**
         * 格式化文件大小
         */
        private fun formatFileSize(bytes: Long): String {
            if (bytes < 0) return "未知大小"
            if (bytes == 0L) return "0 B"
            
            val kb = 1024.0
            val mb = kb * 1024
            val gb = mb * 1024
            
            return when {
                bytes >= gb -> String.format("%.2f GB", bytes / gb)
                bytes >= mb -> String.format("%.2f MB", bytes / mb)
                bytes >= kb -> String.format("%.2f KB", bytes / kb)
                else -> "$bytes B"
            }
        }
    }
    
    private class HistoryDiffCallback : DiffUtil.ItemCallback<DownloadHistory>() {
        override fun areItemsTheSame(oldItem: DownloadHistory, newItem: DownloadHistory): Boolean {
            return oldItem.id == newItem.id
        }
        
        override fun areContentsTheSame(oldItem: DownloadHistory, newItem: DownloadHistory): Boolean {
            return oldItem == newItem
        }
    }
}


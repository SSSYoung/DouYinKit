package com.young.douyindownloader

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView

class ToolsAdapter(private val toolsList: List<ToolsActivity.ToolItem>) :
    RecyclerView.Adapter<ToolsAdapter.ToolViewHolder>() {
    
    class ToolViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvTitle: TextView = itemView.findViewById(R.id.tvToolTitle)
        val tvDescription: TextView = itemView.findViewById(R.id.tvToolDescription)
        val ivIcon: ImageView = itemView.findViewById(R.id.ivToolIcon)
        val ivIconBg: View = itemView.findViewById(R.id.ivToolIconBg)
    }
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ToolViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_tool, parent, false)
        return ToolViewHolder(view)
    }
    
    override fun onBindViewHolder(holder: ToolViewHolder, position: Int) {
        val tool = toolsList[position]
        holder.tvTitle.text = tool.title
        holder.tvDescription.text = tool.description
        holder.ivIcon.setImageResource(tool.iconRes)
        holder.ivIconBg.background = ContextCompat.getDrawable(holder.itemView.context, tool.iconBg)
        
        holder.itemView.setOnClickListener {
            when (tool.title) {
                "视频提取" -> {
                    val intent = Intent(holder.itemView.context, VideoDownloadActivity::class.java)
                    holder.itemView.context.startActivity(intent)
                }
                "音频提取" -> {
                    val intent = Intent(holder.itemView.context, AudioExtractActivity::class.java)
                    holder.itemView.context.startActivity(intent)
                }
                else -> {
                    // 其他功能待开发
                    // TODO: 实现其他工具点击逻辑
                }
            }
        }
    }
    
    override fun getItemCount(): Int = toolsList.size
}

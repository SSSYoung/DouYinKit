package com.young.douyindownloader.ui.tools

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.young.douyindownloader.R
import com.young.douyindownloader.ToolsAdapter
import com.young.douyindownloader.ToolsActivity
import com.young.douyindownloader.databinding.FragmentToolsBinding

/**
 * 工具Fragment
 */
class ToolsFragment : Fragment() {
    
    private var _binding: FragmentToolsBinding? = null
    private val binding get() = _binding!!
    private lateinit var toolsAdapter: ToolsAdapter
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentToolsBinding.inflate(inflater, container, false)
        return binding.root
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupViews()
    }
    
    private fun setupViews() {
        // 设置工具列表
        toolsAdapter = ToolsAdapter(getToolsList())
        binding.recyclerViewTools.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerViewTools.adapter = toolsAdapter
    }
    
    private fun getToolsList(): List<ToolsActivity.ToolItem> {
        return listOf(
            // 视频提取
            ToolsActivity.ToolItem(
                title = "视频提取",
                description = "抖音视频链接去水印下载",
                iconBg = R.drawable.bg_icon_purple,
                iconRes = android.R.drawable.ic_media_play
            ),
            // 音频提取
            ToolsActivity.ToolItem(
                title = "音频提取",
                description = "抖音视频链接提取音频",
                iconBg = R.drawable.bg_icon_orange,
                iconRes = android.R.drawable.ic_media_play
            ),
            ToolsActivity.ToolItem(
                title = "功能待开发",
                description = "敬请期待",
                iconBg = R.drawable.bg_icon_pink,
                iconRes = android.R.drawable.ic_media_ff
            ),
            ToolsActivity.ToolItem(
                title = "功能待开发",
                description = "敬请期待",
                iconBg = R.drawable.bg_icon_green,
                iconRes = android.R.drawable.ic_menu_agenda
            ),
            ToolsActivity.ToolItem(
                title = "功能待开发",
                description = "敬请期待",
                iconBg = R.drawable.bg_icon_cyan,
                iconRes = android.R.drawable.ic_menu_camera
            ),
            ToolsActivity.ToolItem(
                title = "功能待开发",
                description = "敬请期待",
                iconBg = R.drawable.bg_icon_purple_pink,
                iconRes = android.R.drawable.ic_menu_compass
            )
        )
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

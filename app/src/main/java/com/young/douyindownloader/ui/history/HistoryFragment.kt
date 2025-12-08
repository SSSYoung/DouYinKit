package com.young.douyindownloader.ui.history

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.young.douyindownloader.databinding.FragmentHistoryBinding
import com.young.douyindownloader.data.DownloadHistory
import com.young.douyindownloader.util.AudioPlayerUtil
import com.young.douyindownloader.util.VideoPlayerUtil
import kotlinx.coroutines.launch

/**
 * 下载历史Fragment
 */
class HistoryFragment : Fragment() {
    
    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!
    
    private val viewModel: HistoryViewModel by viewModels()
    private lateinit var adapter: HistoryAdapter
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupRecyclerView()
        observeHistory()
    }
    
    private fun setupRecyclerView() {
        adapter = HistoryAdapter { history ->
            // 根据 contentType 调用不同的播放工具
            when (history.contentType) {
                "AUDIO" -> {
                    // 播放音频
                    AudioPlayerUtil.playAudio(requireContext(), history.filePath)
                }
                "VIDEO", null -> {
                    // 播放视频（默认）
                    VideoPlayerUtil.playVideo(requireContext(), history.filePath)
                }
                else -> {
                    // 默认播放视频
                    VideoPlayerUtil.playVideo(requireContext(), history.filePath)
                }
            }
        }
        binding.rvHistory.layoutManager = LinearLayoutManager(requireContext())
        binding.rvHistory.adapter = adapter
    }
    
    private fun observeHistory() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.allHistory.collect { historyList ->
                if (historyList.isEmpty()) {
                    // 显示空状态
                    binding.rvHistory.visibility = View.GONE
                    binding.layoutEmpty.visibility = View.VISIBLE
                } else {
                    // 显示列表
                    binding.rvHistory.visibility = View.VISIBLE
                    binding.layoutEmpty.visibility = View.GONE
                    adapter.submitList(historyList)
                }
            }
        }
    }
    
    
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

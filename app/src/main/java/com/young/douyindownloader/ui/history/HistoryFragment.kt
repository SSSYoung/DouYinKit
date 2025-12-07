package com.young.douyindownloader.ui.history

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.young.douyindownloader.databinding.FragmentHistoryBinding

/**
 * 下载历史Fragment
 */
class HistoryFragment : Fragment() {
    
    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!
    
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
        
        // 占位内容
        binding.tvPlaceholder.text = "下载历史功能开发中..."
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

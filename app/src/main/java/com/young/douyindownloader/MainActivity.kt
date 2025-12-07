package com.young.douyindownloader

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import coil.load
import com.young.douyindownloader.databinding.ActivityMainBinding
import com.young.douyindownloader.ui.MainViewModel
import com.young.douyindownloader.ui.UiState
import com.young.douyindownloader.util.LinkParser
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModels()
    
    private var pendingShareText: String? = null
    
    // 权限请求
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            // 权限已授予，继续下载
            pendingShareText?.let {
                viewModel.parseAndDownload(it, this)
                pendingShareText = null
            }
        } else {
            Toast.makeText(
                this,
                "需要存储权限才能保存视频到相册",
                Toast.LENGTH_LONG
            ).show()
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        // 初始化下载服务
        viewModel.initDownloadService(this)
        
        setupViews()
        observeViewModel()
        
        // 临时：添加跳转到工具页面的按钮（用于调试UI）
        // 可以在布局文件中添加一个按钮，或者使用FAB
    }
    
    private fun setupViews() {
        binding.btnDownload.setOnClickListener {
            val shareText = binding.etShareLink.text?.toString() ?: ""
            
            if (shareText.isBlank()) {
                Toast.makeText(this, R.string.invalid_link, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            
            if (!LinkParser.isValidDouyinLink(shareText)) {
                Toast.makeText(this, R.string.invalid_link, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            
            // 检查权限
            if (checkStoragePermission()) {
                viewModel.parseAndDownload(shareText, this)
            } else {
                pendingShareText = shareText
                requestStoragePermission()
            }
        }
        
        // 点击错误区域清除错误
        binding.tvError.setOnClickListener {
            viewModel.clearError()
        }
    }
    
    /**
     * 检查存储权限
     */
    private fun checkStoragePermission(): Boolean {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                // Android 13+ 不需要写入权限（使用 MediaStore）
                true
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                // Android 10-12 不需要写入权限（使用 MediaStore）
                true
            }
            else -> {
                // Android 9 及以下需要 WRITE_EXTERNAL_STORAGE
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
    }
    
    /**
     * 请求存储权限
     */
    private fun requestStoragePermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            // Android 9 及以下需要请求 WRITE_EXTERNAL_STORAGE
            requestPermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            // Android 10+ 不需要权限，直接继续
            pendingShareText?.let {
                viewModel.parseAndDownload(it, this)
                pendingShareText = null
            }
        }
    }
    
    private fun observeViewModel() {
        // 观察UI状态
        viewModel.uiState.observe(this) { state ->
            when (state) {
                is UiState.Idle -> {
                    binding.progressBar.visibility = View.GONE
                    binding.tvProgress.visibility = View.GONE
                    binding.btnDownload.isEnabled = true
                }
                is UiState.Loading -> {
                    binding.progressBar.visibility = View.VISIBLE
                    binding.tvProgress.visibility = View.VISIBLE
                    binding.tvProgress.text = state.message
                    binding.btnDownload.isEnabled = false
                    binding.cardVideoInfo.visibility = View.GONE
                }
                is UiState.VideoInfoLoaded -> {
                    binding.progressBar.visibility = View.GONE
                    binding.tvProgress.visibility = View.GONE
                    binding.cardVideoInfo.visibility = View.VISIBLE
                }
                is UiState.Downloading -> {
                    binding.progressBar.visibility = View.VISIBLE
                    binding.tvProgress.visibility = View.VISIBLE
                    binding.progressBar.progress = state.progress
                    binding.tvProgress.text = getString(R.string.progress_format, state.progress)
                    binding.btnDownload.isEnabled = false
                }
                is UiState.DownloadComplete -> {
                    binding.progressBar.visibility = View.GONE
                    binding.tvProgress.visibility = View.VISIBLE
                    binding.tvProgress.text = getString(R.string.download_success)
                    binding.btnDownload.isEnabled = true
                    binding.tvStatus.text = "已保存到: ${state.filePath}"
                    
                    Toast.makeText(
                        this,
                        getString(R.string.download_success),
                        Toast.LENGTH_LONG
                    ).show()
                }
                is UiState.Error -> {
                    binding.progressBar.visibility = View.GONE
                    binding.tvProgress.visibility = View.GONE
                    binding.btnDownload.isEnabled = true
                }
            }
        }
        
        // 观察视频信息
        viewModel.videoInfo.observe(this) { videoInfo ->
            videoInfo?.let {
                binding.tvTitle.text = it.title
                binding.tvAuthor.text = getString(R.string.author_label, it.author)
                
                // 加载封面图
                if (it.coverUrl.isNotEmpty()) {
                    binding.ivCover.load(it.coverUrl) {
                        placeholder(android.R.drawable.ic_menu_gallery)
                        error(android.R.drawable.ic_menu_report_image)
                    }
                }
                
                binding.tvStatus.text = "准备下载..."
            }
        }
        
        // 观察错误消息
        viewModel.errorMessage.observe(this) { error ->
            if (error != null) {
                binding.tvError.text = error
                binding.tvError.visibility = View.VISIBLE
                binding.btnDownload.isEnabled = true
            } else {
                binding.tvError.visibility = View.GONE
            }
        }
    }
}

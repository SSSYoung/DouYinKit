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
import coil.load
import com.young.douyindownloader.databinding.ActivityVideoDownloadBinding
import com.young.douyindownloader.ui.MainViewModel
import com.young.douyindownloader.ui.UiState
import com.young.douyindownloader.util.LinkParser

class VideoDownloadActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityVideoDownloadBinding
    private val viewModel: MainViewModel by viewModels()
    
    private var pendingShareText: String? = null
    
    // 权限请求
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            // 权限已授予，继续下载
            viewModel.videoInfo.value?.let {
                viewModel.downloadVideo(it, this)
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
        binding = ActivityVideoDownloadBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        // 初始化下载服务
        viewModel.initDownloadService(this)
        
        setupViews()
        observeViewModel()
    }
    
    private fun setupViews() {
        // 粘贴按钮
        binding.btnPaste.setOnClickListener {
            val clipboard = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            val clipData = clipboard.primaryClip
            if (clipData != null && clipData.itemCount > 0) {
                val text = clipData.getItemAt(0)?.text?.toString() ?: ""
                binding.etShareLink.setText(text)
            }
        }
        
        // 清除按钮
        binding.btnClear.setOnClickListener {
            binding.etShareLink.setText("")
            binding.etShareLink.clearFocus()
        }
        
        // 解析按钮
        binding.btnParse.setOnClickListener {
            val shareText = binding.etShareLink.text?.toString() ?: ""
            
            if (shareText.isBlank()) {
                Toast.makeText(this, R.string.invalid_link, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            
            if (!LinkParser.isValidDouyinLink(shareText)) {
                Toast.makeText(this, R.string.invalid_link, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            
            viewModel.parseVideo(shareText)
        }
        
        // 下载按钮
        binding.btnDownload.setOnClickListener {
            android.util.Log.d("VideoDownload", "下载按钮被点击")
            
            // 添加触觉反馈
            binding.btnDownload.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
            
            val videoInfo = viewModel.videoInfo.value
            if (videoInfo == null) {
                val message = "请先解析视频链接"
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                android.util.Log.d("VideoDownload", "videoInfo 为 null，显示提示: $message")
                return@setOnClickListener
            }
            
            android.util.Log.d("VideoDownload", "开始下载，videoInfo: ${videoInfo.title}, downloadUrl: ${videoInfo.downloadUrl}")
            
            // 检查权限
            if (checkStoragePermission()) {
                android.util.Log.d("VideoDownload", "权限已授予，开始下载")
                viewModel.downloadVideo(videoInfo, this)
            } else {
                android.util.Log.d("VideoDownload", "需要请求权限")
                requestStoragePermission()
            }
        }
        
        // 确保按钮初始状态是启用的和可点击的
        binding.btnDownload.isEnabled = true
        binding.btnDownload.isClickable = true
        binding.btnDownload.isFocusable = true
        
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
            viewModel.videoInfo.value?.let {
                viewModel.downloadVideo(it, this)
            }
        }
    }
    
    private fun observeViewModel() {
        // 观察UI状态
        viewModel.uiState.observe(this) { state ->
            android.util.Log.d("VideoDownload", "UI状态变化: ${state.javaClass.simpleName}")
            when (state) {
                is UiState.Idle -> {
                    binding.progressBar.visibility = View.GONE
                    binding.tvProgress.visibility = View.GONE
                    binding.btnParse.isEnabled = true
                    binding.btnDownload.isEnabled = true
                }
                is UiState.Loading -> {
                    binding.progressBar.visibility = View.VISIBLE
                    binding.tvProgress.visibility = View.VISIBLE
                    binding.tvProgress.text = state.message
                    binding.btnParse.isEnabled = false
                    binding.btnDownload.isEnabled = false
                    binding.cardVideoInfo.visibility = View.GONE
                }
                is UiState.VideoInfoLoaded -> {
                    binding.progressBar.visibility = View.GONE
                    binding.tvProgress.visibility = View.GONE
                    binding.cardVideoInfo.visibility = View.VISIBLE
                    binding.btnParse.isEnabled = true
                    binding.btnDownload.isEnabled = true
                    android.util.Log.d("VideoDownload", "视频信息已加载，下载按钮已启用")
                }
                is UiState.Downloading -> {
                    binding.progressBar.visibility = View.VISIBLE
                    binding.tvProgress.visibility = View.VISIBLE
                    binding.progressBar.progress = state.progress
                    binding.tvProgress.text = getString(R.string.progress_format, state.progress)
                    binding.btnParse.isEnabled = false
                    binding.btnDownload.isEnabled = false
                }
                is UiState.DownloadComplete -> {
                    binding.progressBar.visibility = View.GONE
                    binding.tvProgress.visibility = View.VISIBLE
                    binding.tvProgress.text = getString(R.string.download_success)
                    binding.btnParse.isEnabled = true
                    binding.btnDownload.isEnabled = true
                    binding.tvStatus.text = "已保存到: ${state.filePath}"
                    binding.tvStatus.visibility = View.VISIBLE
                    
                    Toast.makeText(
                        this,
                        getString(R.string.download_success),
                        Toast.LENGTH_LONG
                    ).show()
                }
                is UiState.Error -> {
                    binding.progressBar.visibility = View.GONE
                    binding.tvProgress.visibility = View.GONE
                    binding.btnParse.isEnabled = true
                    binding.btnDownload.isEnabled = true
                    android.util.Log.e("VideoDownload", "错误状态: ${state.message}")
                }
            }
        }
        
        // 观察视频信息
        viewModel.videoInfo.observe(this) { videoInfo ->
            if (videoInfo != null) {
                android.util.Log.d("VideoDownload", "收到视频信息: ${videoInfo.title}")
                binding.tvTitle.text = videoInfo.title
                binding.tvAuthor.text = getString(R.string.author_label, videoInfo.author)
                
                // 加载封面图
                if (videoInfo.coverUrl.isNotEmpty()) {
                    binding.ivCover.load(videoInfo.coverUrl) {
                        placeholder(android.R.drawable.ic_menu_gallery)
                        error(android.R.drawable.ic_menu_report_image)
                    }
                }
                
                binding.tvStatus.text = "准备下载..."
                binding.tvStatus.visibility = View.VISIBLE
                // 确保下载按钮启用
                binding.btnDownload.isEnabled = true
            } else {
                android.util.Log.d("VideoDownload", "videoInfo 为 null")
            }
        }
        
        // 观察错误消息
        viewModel.errorMessage.observe(this) { error ->
            if (error != null) {
                android.util.Log.e("VideoDownload", "显示错误: $error")
                binding.tvError.text = error
                binding.cardError.visibility = View.VISIBLE
                binding.btnParse.isEnabled = true
                binding.btnDownload.isEnabled = true
                // 显示错误 Toast
                Toast.makeText(this, error, Toast.LENGTH_LONG).show()
            } else {
                binding.cardError.visibility = View.GONE
            }
        }
        
        // 监听输入框内容变化，显示/隐藏清除按钮
        binding.etShareLink.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                binding.btnClear.visibility = if (s?.isNotEmpty() == true) View.VISIBLE else View.GONE
                binding.btnPaste.visibility = if (s?.isNotEmpty() == true) View.GONE else View.VISIBLE
            }
        })
    }
}

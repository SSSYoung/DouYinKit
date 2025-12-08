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
import com.young.douyindownloader.databinding.ActivityAudioExtractBinding
import com.young.douyindownloader.ui.AudioExtractState
import com.young.douyindownloader.ui.AudioExtractViewModel
import com.young.douyindownloader.util.LinkParser

class AudioExtractActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityAudioExtractBinding
    private val viewModel: AudioExtractViewModel by viewModels()
    
    private var pendingShareText: String? = null
    
    // 权限请求
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            // 权限已授予，继续提取音频
            viewModel.videoInfo.value?.let {
                viewModel.extractAudio(it, this)
            }
        } else {
            Toast.makeText(
                this,
                "需要存储权限才能保存音频文件",
                Toast.LENGTH_LONG
            ).show()
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAudioExtractBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        // 初始化音频提取服务
        viewModel.initAudioExtractService(this)
        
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
        
        // 提取音频按钮
        binding.btnExtract.setOnClickListener {
            android.util.Log.d("AudioExtract", "提取音频按钮被点击")
            
            // 添加触觉反馈
            binding.btnExtract.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
            
            val videoInfo = viewModel.videoInfo.value
            if (videoInfo == null) {
                val message = "请先解析视频链接"
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                android.util.Log.d("AudioExtract", "videoInfo 为 null，显示提示: $message")
                return@setOnClickListener
            }
            
            android.util.Log.d("AudioExtract", "开始提取音频，videoInfo: ${videoInfo.title}, downloadUrl: ${videoInfo.downloadUrl}")
            
            // 检查权限
            if (checkStoragePermission()) {
                android.util.Log.d("AudioExtract", "权限已授予，开始提取音频")
                viewModel.extractAudio(videoInfo, this)
            } else {
                android.util.Log.d("AudioExtract", "需要请求权限")
                requestStoragePermission()
            }
        }
        
        // 确保按钮初始状态是启用的和可点击的
        binding.btnExtract.isEnabled = true
        binding.btnExtract.isClickable = true
        binding.btnExtract.isFocusable = true
        
        // 点击错误区域清除错误
        binding.tvError.setOnClickListener {
            viewModel.clearError()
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
                viewModel.extractAudio(it, this)
            }
        }
    }
    
    private fun observeViewModel() {
        // 观察UI状态
        viewModel.uiState.observe(this) { state ->
            when (state) {
                is AudioExtractState.Idle -> {
                    binding.layoutProgress.visibility = View.GONE
                    binding.progressBar.visibility = View.GONE
                    binding.tvProgress.visibility = View.GONE
                    binding.btnParse.isEnabled = true
                    binding.btnExtract.isEnabled = true
                }
                is AudioExtractState.Loading -> {
                    binding.layoutProgress.visibility = View.VISIBLE
                    binding.progressBar.visibility = View.VISIBLE
                    binding.tvProgress.visibility = View.VISIBLE
                    binding.progressBar.isIndeterminate = true
                    binding.tvProgress.text = state.message
                    binding.btnParse.isEnabled = false
                    binding.btnExtract.isEnabled = false
                    binding.cardVideoInfo.visibility = View.GONE
                }
                is AudioExtractState.VideoInfoLoaded -> {
                    binding.layoutProgress.visibility = View.GONE
                    binding.progressBar.visibility = View.GONE
                    binding.tvProgress.visibility = View.GONE
                    binding.progressBar.isIndeterminate = false
                    binding.cardVideoInfo.visibility = View.VISIBLE
                    binding.btnParse.isEnabled = true
                    binding.btnExtract.isEnabled = true
                    android.util.Log.d("AudioExtract", "视频信息已加载，提取按钮已启用")
                }
                is AudioExtractState.Extracting -> {
                    binding.layoutProgress.visibility = View.VISIBLE
                    binding.progressBar.visibility = View.VISIBLE
                    binding.tvProgress.visibility = View.VISIBLE
                    binding.progressBar.max = 100
                    
                    if (state.total > 0) {
                        binding.progressBar.progress = state.progress
                        binding.progressBar.isIndeterminate = false
                        
                        val extractedSize = formatFileSize(state.extracted)
                        val totalSize = formatFileSize(state.total)
                        binding.tvProgress.text = "提取中: $state.progress% ($extractedSize / $totalSize)"
                    } else {
                        binding.progressBar.isIndeterminate = true
                        val extractedSize = formatFileSize(state.extracted)
                        binding.tvProgress.text = "提取中: $extractedSize"
                    }
                    binding.btnParse.isEnabled = false
                    binding.btnExtract.isEnabled = false
                }
                is AudioExtractState.ExtractComplete -> {
                    binding.layoutProgress.visibility = View.GONE
                    binding.progressBar.visibility = View.GONE
                    binding.tvProgress.visibility = View.GONE
                    binding.btnParse.isEnabled = true
                    binding.btnExtract.isEnabled = true
                    
                    // 格式化文件大小
                    val fileSizeStr = if (state.fileSize > 0) {
                        formatFileSize(state.fileSize)
                    } else {
                        "未知大小"
                    }
                    binding.tvStatus.text = "音频提取成功！文件大小: $fileSizeStr\n保存路径: ${state.filePath}"
                    binding.tvStatus.visibility = View.VISIBLE
                    
                    // 显示成功 Toast
                    val successMessage = "音频提取成功！文件大小: $fileSizeStr"
                    Toast.makeText(
                        this,
                        successMessage,
                        Toast.LENGTH_LONG
                    ).show()
                }
                is AudioExtractState.Error -> {
                    binding.layoutProgress.visibility = View.GONE
                    binding.progressBar.visibility = View.GONE
                    binding.tvProgress.visibility = View.GONE
                    binding.progressBar.isIndeterminate = false
                    binding.btnParse.isEnabled = true
                    binding.btnExtract.isEnabled = true
                    android.util.Log.e("AudioExtract", "错误状态: ${state.message}")
                }
            }
        }
        
        // 观察视频信息
        viewModel.videoInfo.observe(this) { videoInfo ->
            if (videoInfo != null) {
                android.util.Log.d("AudioExtract", "收到视频信息: ${videoInfo.title}")
                binding.tvTitle.text = videoInfo.title
                binding.tvAuthor.text = getString(R.string.author_label, videoInfo.author)
                
                // 加载封面图
                if (videoInfo.coverUrl.isNotEmpty()) {
                    binding.ivCover.load(videoInfo.coverUrl) {
                        placeholder(android.R.drawable.ic_menu_gallery)
                        error(android.R.drawable.ic_menu_report_image)
                    }
                }
                
                binding.tvStatus.text = "准备提取音频..."
                binding.tvStatus.visibility = View.VISIBLE
                // 确保提取按钮启用
                binding.btnExtract.isEnabled = true
            } else {
                android.util.Log.d("AudioExtract", "videoInfo 为 null")
            }
        }
        
        // 观察错误消息
        viewModel.errorMessage.observe(this) { error ->
            if (error != null) {
                android.util.Log.e("AudioExtract", "显示错误: $error")
                binding.tvError.text = error
                binding.cardError.visibility = View.VISIBLE
                binding.btnParse.isEnabled = true
                binding.btnExtract.isEnabled = true
                // 显示错误 Toast
                Toast.makeText(this, error, Toast.LENGTH_LONG).show()
            } else {
                binding.cardError.visibility = View.GONE
            }
        }
    }
    
    /**
     * 格式化文件大小
     */
    private fun formatFileSize(bytes: Long): String {
        if (bytes < 0) return "未知"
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


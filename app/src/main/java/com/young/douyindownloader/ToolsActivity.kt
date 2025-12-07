package com.young.douyindownloader

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.young.douyindownloader.databinding.ActivityToolsBinding
import com.young.douyindownloader.ui.history.HistoryFragment
import com.young.douyindownloader.ui.profile.ProfileFragment
import com.young.douyindownloader.ui.tools.ToolsFragment

class ToolsActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityToolsBinding
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityToolsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        setupViews(savedInstanceState)
    }
    
    private fun setupViews(savedInstanceState: Bundle?) {
        // 默认显示工具Fragment
        if (savedInstanceState == null) {
            showFragment(ToolsFragment())
        }
        
        // 底部导航点击切换Fragment
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_tools -> {
                    showFragment(ToolsFragment())
                    true
                }
                R.id.nav_history -> {
                    showFragment(HistoryFragment())
                    true
                }
                R.id.nav_profile -> {
                    showFragment(ProfileFragment())
                    true
                }
                else -> false
            }
        }
        
        // 默认选中工具tab
        binding.bottomNavigation.selectedItemId = R.id.nav_tools
    }
    
    private fun showFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }
    
    data class ToolItem(
        val title: String,
        val description: String,
        val iconBg: Int,
        val iconRes: Int
    )
}

package com.young.douyindownloader.util

import java.util.regex.Pattern

/**
 * 链接解析工具
 */
object LinkParser {
    
    /**
     * 从文本中提取抖音分享链接
     */
    fun extractShareLink(text: String): String? {
        val urlPattern = Pattern.compile(
            "https?://(?:[a-zA-Z]|[0-9]|[$-_@.&+]|[!*(),]|(?:%[0-9a-fA-F][0-9a-fA-F]))+"
        )
        val matcher = urlPattern.matcher(text)
        return if (matcher.find()) {
            matcher.group()
        } else {
            null
        }
    }
    
    /**
     * 验证是否为有效的抖音链接
     */
    fun isValidDouyinLink(text: String): Boolean {
        val link = extractShareLink(text) ?: return false
        return link.contains("douyin.com") || link.contains("iesdouyin.com")
    }
}


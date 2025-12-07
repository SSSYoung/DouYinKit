package com.young.douyindownloader.service

import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.young.douyindownloader.data.VideoInfo
import com.young.douyindownloader.util.LinkParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.regex.Pattern

/**
 * 视频解析服务
 * 参考 douyin-mcp-server 的 Python 实现
 */
class VideoParser {
    
    companion object {
        private const val TAG = "DouYinParser"
    }
    
    private val client = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
    
    private val gson = Gson()
    
    // 模拟移动端User-Agent
    private val userAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_2 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) EdgiOS/121.0.2277.107 Version/17.0 Mobile/15E148 Safari/604.1"
    
    /**
     * 解析抖音分享链接，获取视频信息
     */
    suspend fun parseShareUrl(shareText: String): VideoInfo = withContext(Dispatchers.IO) {
        try {
            // 1. 提取分享链接
            val shareUrl = LinkParser.extractShareLink(shareText)
                ?: run {
                    val errorMsg = "未找到有效的分享链接, shareText: $shareText"
                    Log.e(TAG, errorMsg)
                    throw IllegalArgumentException("未找到有效的分享链接")
                }
            
            Log.d(TAG, "开始解析分享链接: $shareUrl")
            
            // 2. 访问短链接获取重定向后的video_id
            val shareRequest = Request.Builder()
                .url(shareUrl)
                .header("User-Agent", userAgent)
                .build()
            
            val shareResponse = try {
                client.newCall(shareRequest).execute()
            } catch (e: Exception) {
                val errorMsg = "访问分享链接失败, shareUrl: $shareUrl"
                Log.e(TAG, errorMsg, e)
                throw Exception("访问分享链接失败: ${e.message}")
            }
            
            val finalUrl = shareResponse.request.url.toString()
            Log.d(TAG, "重定向后的URL: $finalUrl")
            
            // 从URL中提取video_id
            val videoId = extractVideoIdFromUrl(finalUrl)
                ?: run {
                    val errorMsg = "无法从链接中提取视频ID, finalUrl: $finalUrl"
                    Log.e(TAG, errorMsg)
                    throw IllegalArgumentException("无法从链接中提取视频ID")
                }
            
            Log.d(TAG, "提取到视频ID: $videoId")
            
            // 3. 访问 iesdouyin.com 获取视频页面
            val videoPageUrl = "https://www.iesdouyin.com/share/video/$videoId"
            val pageRequest = Request.Builder()
                .url(videoPageUrl)
                .header("User-Agent", userAgent)
                .build()
            
            val pageResponse = try {
                client.newCall(pageRequest).execute()
            } catch (e: Exception) {
                val errorMsg = "访问视频页面失败, videoPageUrl: $videoPageUrl"
                Log.e(TAG, errorMsg, e)
                throw Exception("访问视频页面失败: ${e.message}")
            }
            
            if (!pageResponse.isSuccessful) {
                val errorMsg = "获取视频页面失败: HTTP ${pageResponse.code}, videoPageUrl: $videoPageUrl"
                Log.e(TAG, errorMsg)
                throw Exception("获取视频页面失败: ${pageResponse.code}")
            }
            
            val html = pageResponse.body?.string()
                ?: run {
                    val errorMsg = "视频页面内容为空, videoId: $videoId"
                    Log.e(TAG, errorMsg)
                    throw Exception("视频页面内容为空")
                }
            
            // 4. 使用正则表达式提取 window._ROUTER_DATA 中的JSON数据
            val routerDataJson = extractRouterData(html)
                ?: run {
                    val errorMsg = "从HTML中解析视频信息失败, videoId: $videoId, htmlLength: ${html.length}"
                    Log.e(TAG, errorMsg)
                    throw Exception("从HTML中解析视频信息失败")
                }
            
            Log.d(TAG, "成功提取ROUTER_DATA, videoId: $videoId")
            
            // 5. 解析JSON获取视频信息
            val jsonObject = try {
                gson.fromJson(routerDataJson, JsonObject::class.java)
            } catch (e: Exception) {
                val errorMsg = "解析JSON失败, videoId: $videoId"
                Log.e(TAG, errorMsg, e)
                throw Exception("解析JSON失败: ${e.message}")
            }
            
            val videoInfo = extractVideoInfoFromJson(jsonObject, videoId)
            Log.d(TAG, "解析成功, videoId: $videoId, title: ${videoInfo.title}")
            
            videoInfo
        } catch (e: Exception) {
            Log.e(TAG, "解析分享链接失败, shareText: $shareText", e)
            throw e
        }
    }
    
    /**
     * 从URL中提取video_id
     */
    private fun extractVideoIdFromUrl(url: String): String? {
        // 移除查询参数
        val cleanUrl = url.split("?")[0].trimEnd('/')
        // 获取最后一个路径段
        val parts = cleanUrl.split("/")
        return parts.lastOrNull()?.takeIf { it.isNotBlank() && it != "video" }
    }
    
    /**
     * 从HTML中提取 window._ROUTER_DATA 的JSON内容
     */
    private fun extractRouterData(html: String): String? {
        val pattern = Pattern.compile(
            "window\\._ROUTER_DATA\\s*=\\s*(.*?)</script>",
            Pattern.DOTALL
        )
        val matcher = pattern.matcher(html)
        
        return if (matcher.find()) {
            matcher.group(1)?.trim()
        } else {
            null
        }
    }
    
    /**
     * 从JSON中提取视频信息
     */
    private fun extractVideoInfoFromJson(jsonObject: JsonObject, videoId: String): VideoInfo {
        val loaderData = jsonObject.getAsJsonObject("loaderData")
            ?: run {
                val errorMsg = "无法找到loaderData, videoId: $videoId"
                Log.e(TAG, errorMsg)
                throw Exception("无法找到loaderData")
            }
        
        // 尝试获取视频信息
        val videoPageKey = "video_(id)/page"
        val notePageKey = "note_(id)/page"
        
        val videoInfoRes = when {
            loaderData.has(videoPageKey) -> {
                loaderData.getAsJsonObject(videoPageKey)
                    .getAsJsonObject("videoInfoRes")
            }
            loaderData.has(notePageKey) -> {
                loaderData.getAsJsonObject(notePageKey)
                    .getAsJsonObject("videoInfoRes")
            }
            else -> {
                val errorMsg = "无法从JSON中解析视频或图集信息, videoId: $videoId"
                Log.e(TAG, errorMsg)
                throw Exception("无法从JSON中解析视频或图集信息")
            }
        }
        
        val itemList = videoInfoRes.getAsJsonArray("item_list")
            ?: run {
                val errorMsg = "item_list为空, videoId: $videoId"
                Log.e(TAG, errorMsg)
                throw Exception("item_list为空")
            }
        
        if (itemList.size() == 0) {
            val errorMsg = "item_list中没有数据, videoId: $videoId"
            Log.e(TAG, errorMsg)
            throw Exception("item_list中没有数据")
        }
        
        val item = itemList[0].asJsonObject
        val video = item.getAsJsonObject("video")
        val playAddr = video.getAsJsonObject("play_addr")
        val urlList = playAddr.getAsJsonArray("url_list")
        
        if (urlList.size() == 0) {
            val errorMsg = "视频URL列表为空, videoId: $videoId"
            Log.e(TAG, errorMsg)
            throw Exception("视频URL列表为空")
        }
        
        // 获取无水印链接（将playwm替换为play）
        val videoUrl = urlList[0].asString.replace("playwm", "play")
        
        // 获取视频描述
        val desc = item.get("desc")?.asString?.trim() ?: "douyin_$videoId"
        // 替换文件名中的非法字符
        val safeTitle = desc.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        
        // 获取作者信息
        val author = item.getAsJsonObject("author")?.get("nickname")?.asString ?: ""
        
        // 获取封面图
        val cover = video.getAsJsonObject("cover")
        val coverUrl = cover?.getAsJsonArray("url_list")?.get(0)?.asString ?: ""
        
        return VideoInfo(
            videoId = videoId,
            title = safeTitle,
            downloadUrl = videoUrl,
            coverUrl = coverUrl,
            author = author,
            description = desc
        )
    }
}


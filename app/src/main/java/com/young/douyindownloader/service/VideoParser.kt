package com.young.douyindownloader.service

import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.young.douyindownloader.data.VideoInfo
import com.young.douyindownloader.util.LinkParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern

/**
 * 视频解析服务
 * 参考 douyin-mcp-server 的 Python 实现
 */
class VideoParser {
    
    companion object {
        private const val TAG = "DouYinParser"
    }
    
    // 内存Cookie罐：抖音要求携带ttwid Cookie，分享页SSR才会注入videoInfoRes
    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()
    
    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            cookieStore.getOrPut(url.host) { mutableListOf() }.apply {
                cookies.forEach { newCookie ->
                    removeAll { it.name == newCookie.name }
                    add(newCookie)
                }
            }
        }
        
        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            return cookieStore[url.host] ?: emptyList()
        }
    }
    
    private val client = OkHttpClient.Builder()
        .cookieJar(cookieJar)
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
            
            // 3. 访问 iesdouyin.com 获取视频页面（需要先持有ttwid Cookie）
            val videoPageUrl = "https://www.iesdouyin.com/share/video/$videoId"
            ensureTtwidCookie()
            var html = fetchVideoPage(videoPageUrl)
            
            // 4. 使用正则表达式提取 window._ROUTER_DATA 中的JSON数据
            var routerDataJson = extractRouterData(html)
            var videoInfo: VideoInfo? = tryParseVideoInfo(routerDataJson, videoId)
            
            // 5. videoInfoRes为空说明ttwid失效，清除Cookie重新预热后重试一次
            if (videoInfo == null) {
                Log.w(TAG, "videoInfoRes为空，重新获取ttwid后重试, videoId: $videoId")
                cookieStore.clear()
                ensureTtwidCookie()
                html = fetchVideoPage(videoPageUrl)
                routerDataJson = extractRouterData(html)
                    ?: run {
                        val errorMsg = "从HTML中解析视频信息失败, videoId: $videoId, htmlLength: ${html.length}"
                        Log.e(TAG, errorMsg)
                        throw Exception("从HTML中解析视频信息失败")
                    }
                videoInfo = tryParseVideoInfo(routerDataJson, videoId)
                    ?: throw Exception("获取视频信息失败（抖音页面结构可能已更新）")
            }
            
            Log.d(TAG, "解析成功, videoId: $videoId, title: ${videoInfo.title}")
            
            videoInfo
        } catch (e: Exception) {
            Log.e(TAG, "解析分享链接失败, shareText: $shareText", e)
            throw e
        }
    }
    
    /**
     * 预热获取ttwid Cookie（访问iesdouyin首页，服务端会通过Set-Cookie下发ttwid）
     */
    private fun ensureTtwidCookie() {
        val hasTtwid = cookieStore["www.iesdouyin.com"]?.any { it.name == "ttwid" } == true
        if (hasTtwid) return
        
        val warmupRequest = Request.Builder()
            .url("https://www.iesdouyin.com/")
            .header("User-Agent", userAgent)
            .build()
        try {
            client.newCall(warmupRequest).execute().use { response ->
                Log.d(TAG, "ttwid预热完成, code: ${response.code}")
            }
        } catch (e: Exception) {
            Log.w(TAG, "ttwid预热失败: ${e.message}")
        }
    }
    
    /**
     * 请求视频分享页HTML
     */
    private fun fetchVideoPage(videoPageUrl: String): String {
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
        
        pageResponse.use { response ->
            if (!response.isSuccessful) {
                val errorMsg = "获取视频页面失败: HTTP ${response.code}, videoPageUrl: $videoPageUrl"
                Log.e(TAG, errorMsg)
                throw Exception("获取视频页面失败: ${response.code}")
            }
            
            return response.body?.string()
                ?: run {
                    val errorMsg = "视频页面内容为空"
                    Log.e(TAG, errorMsg)
                    throw Exception("视频页面内容为空")
                }
        }
    }
    
    /**
     * 尝试解析视频信息，结构不匹配时返回null（而不是抛异常），便于重试
     */
    private fun tryParseVideoInfo(routerDataJson: String?, videoId: String): VideoInfo? {
        if (routerDataJson == null) return null
        
        val jsonObject = try {
            gson.fromJson(routerDataJson, JsonObject::class.java)
        } catch (e: Exception) {
            Log.w(TAG, "解析ROUTER_DATA JSON失败, videoId: $videoId", e)
            return null
        }
        
        Log.d(TAG, "成功提取ROUTER_DATA, videoId: $videoId")
        return try {
            extractVideoInfoFromJson(jsonObject, videoId)
        } catch (e: Exception) {
            Log.w(TAG, "提取视频信息失败, videoId: $videoId, ${e.message}")
            null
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
                    ?.getAsJsonObject("videoInfoRes")
            }
            loaderData.has(notePageKey) -> {
                loaderData.getAsJsonObject(notePageKey)
                    ?.getAsJsonObject("videoInfoRes")
            }
            else -> null
        }
        
        if (videoInfoRes == null) {
            val errorMsg = "videoInfoRes为空（ttwid Cookie缺失或已失效）, videoId: $videoId"
            Log.e(TAG, errorMsg)
            throw Exception("videoInfoRes为空")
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


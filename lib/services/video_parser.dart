import 'dart:convert';
import 'dart:developer' as developer;

import 'package:cookie_jar/cookie_jar.dart';
import 'package:dio/dio.dart';
import 'package:dio_cookie_manager/dio_cookie_manager.dart';
import 'package:douyin_kit_flutter/data/video_info.dart';
import 'package:douyin_kit_flutter/utils/link_parser.dart';

/// 解析异常
class ParseException implements Exception {
  final String message;
  ParseException(this.message);

  @override
  String toString() => 'ParseException: $message';
}

/// 视频解析服务
/// 移植自 Android 版 VideoParser.kt（参考 douyin-mcp-server 的 Python 实现）
class VideoParser {
  static const String _tag = 'DouYinParser';

  // 模拟移动端User-Agent
  static const String _userAgent =
      'Mozilla/5.0 (iPhone; CPU iPhone OS 17_2 like Mac OS X) AppleWebKit/605.1.15 '
      '(KHTML, like Gecko) EdgiOS/121.0.0277.107 Version/17.0 Mobile/15E148 Safari/604.1';

  static final RegExp _routerDataPattern = RegExp(
    r'window\._ROUTER_DATA\s*=\s*(.*?)</script>',
    dotAll: true,
  );

  late Dio _dio;
  CookieJar _cookieJar = DefaultCookieJar();

  VideoParser() {
    _dio = _buildDio(_cookieJar);
  }

  Dio _buildDio(CookieJar cookieJar) {
    final dio = Dio(BaseOptions(
      headers: {'User-Agent': _userAgent},
      followRedirects: true,
      maxRedirects: 5,
      connectTimeout: const Duration(seconds: 15),
      receiveTimeout: const Duration(seconds: 30),
    ));
    // CookieJar自动保存/携带iesdouyin下发的Cookie（ttwid）
    dio.interceptors.add(CookieManager(cookieJar));
    return dio;
  }

  /// 清除Cookie并重建客户端（ttwid失效时重试使用）
  void _resetCookies() {
    _cookieJar = DefaultCookieJar();
    _dio = _buildDio(_cookieJar);
  }

  /// 解析抖音分享链接，获取视频信息
  Future<VideoInfo> parseShareUrl(String shareText) async {
    try {
      // 1. 提取分享链接
      final shareUrl = LinkParser.extractShareLink(shareText);
      if (shareUrl == null) {
        _log('未找到有效的分享链接, shareText: $shareText');
        throw ParseException('未找到有效的分享链接');
      }

      _log('开始解析分享链接: $shareUrl');

      // 2. 访问短链接获取重定向后的video_id
      String finalUrl;
      try {
        final shareResponse = await _dio.get<String>(shareUrl);
        finalUrl = shareResponse.realUri.toString();
      } catch (e) {
        _log('访问分享链接失败, shareUrl: $shareUrl, $e');
        throw ParseException('访问分享链接失败');
      }

      _log('重定向后的URL: $finalUrl');

      // 从URL中提取video_id
      final videoId = _extractVideoIdFromUrl(finalUrl);
      if (videoId == null) {
        _log('无法从链接中提取视频ID, finalUrl: $finalUrl');
        throw ParseException('无法从链接中提取视频ID');
      }

      _log('提取到视频ID: $videoId');

      // 3. 访问 iesdouyin.com 获取视频页面（需要先持有ttwid Cookie）
      final videoPageUrl = 'https://www.iesdouyin.com/share/video/$videoId';
      await _ensureTtwidCookie(videoPageUrl);
      var html = await _fetchVideoPage(videoPageUrl);

      // 4. 提取 window._ROUTER_DATA 中的JSON数据并解析
      var videoInfo = _tryParseVideoInfo(_extractRouterData(html), videoId);

      // 5. videoInfoRes为空说明ttwid失效，清除Cookie重新预热后重试一次
      if (videoInfo == null) {
        _log('videoInfoRes为空，重新获取ttwid后重试, videoId: $videoId');
        _resetCookies();
        await _ensureTtwidCookie(videoPageUrl);
        html = await _fetchVideoPage(videoPageUrl);

        final routerDataJson = _extractRouterData(html);
        if (routerDataJson == null) {
          _log('从HTML中解析视频信息失败, videoId: $videoId, htmlLength: ${html.length}');
          throw ParseException('从HTML中解析视频信息失败');
        }
        videoInfo = _tryParseVideoInfo(routerDataJson, videoId);
        if (videoInfo == null) {
          throw ParseException('获取视频信息失败（抖音页面结构可能已更新）');
        }
      }

      _log('解析成功, videoId: $videoId, title: ${videoInfo.title}');
      return videoInfo;
    } catch (e) {
      if (e is ParseException) rethrow;
      _log('解析分享链接失败, shareText: $shareText, $e');
      throw ParseException('解析失败: $e');
    }
  }

  /// 预热获取ttwid Cookie
  /// 注意：抖音首页会重定向到www.douyin.com且不下发ttwid，
  /// ttwid由iesdouyin分享页首次访问时通过Set-Cookie下发，
  /// 所以用分享页本身做预热源（首次请求拿空壳，Cookie到手后二次请求才有数据）
  Future<void> _ensureTtwidCookie(String videoPageUrl) async {
    final cookies = await _cookieJar
        .loadForRequest(Uri.parse('https://www.iesdouyin.com/'));
    if (cookies.any((c) => c.name == 'ttwid')) return;

    try {
      await _dio.get<String>(videoPageUrl);
      _log('ttwid预热完成');
    } catch (e) {
      _log('ttwid预热失败: $e');
    }
  }

  /// 请求视频分享页HTML
  Future<String> _fetchVideoPage(String videoPageUrl) async {
    try {
      final response = await _dio.get<String>(videoPageUrl);
      final html = response.data;
      if (html == null || html.isEmpty) {
        _log('视频页面内容为空');
        throw ParseException('视频页面内容为空');
      }
      return html;
    } on ParseException {
      rethrow;
    } on DioException catch (e) {
      _log('访问视频页面失败, videoPageUrl: $videoPageUrl, $e');
      throw ParseException(
          '获取视频页面失败: ${e.response?.statusCode ?? e.message}');
    }
  }

  /// 尝试解析视频信息，结构不匹配时返回null（而不是抛异常），便于重试
  VideoInfo? _tryParseVideoInfo(String? routerDataJson, String videoId) {
    if (routerDataJson == null) return null;

    Map<String, dynamic> jsonObject;
    try {
      jsonObject = jsonDecode(routerDataJson) as Map<String, dynamic>;
    } catch (e) {
      _log('解析ROUTER_DATA JSON失败, videoId: $videoId, $e');
      return null;
    }

    _log('成功提取ROUTER_DATA, videoId: $videoId');
    try {
      return _extractVideoInfoFromJson(jsonObject, videoId);
    } catch (e) {
      _log('提取视频信息失败, videoId: $videoId, $e');
      return null;
    }
  }

  /// 从URL中提取video_id
  String? _extractVideoIdFromUrl(String url) {
    // 移除查询参数
    final cleanUrl = url.split('?').first.replaceAll(RegExp(r'/+$'), '');
    // 获取最后一个路径段
    final parts = cleanUrl.split('/');
    final last = parts.isNotEmpty ? parts.last : '';
    if (last.isEmpty || last == 'video') return null;
    return last;
  }

  /// 从HTML中提取 window._ROUTER_DATA 的JSON内容
  String? _extractRouterData(String html) {
    final match = _routerDataPattern.firstMatch(html);
    return match?.group(1)?.trim();
  }

  /// 从JSON中提取视频信息
  VideoInfo _extractVideoInfoFromJson(
      Map<String, dynamic> jsonObject, String videoId) {
    final loaderData = jsonObject['loaderData'] as Map<String, dynamic>?;
    if (loaderData == null) {
      _log('无法找到loaderData, videoId: $videoId');
      throw ParseException('无法找到loaderData');
    }

    // 尝试获取视频信息（视频页/图集页）
    const videoPageKey = 'video_(id)/page';
    const notePageKey = 'note_(id)/page';

    Map<String, dynamic>? videoInfoRes;
    if (loaderData.containsKey(videoPageKey)) {
      videoInfoRes = (loaderData[videoPageKey] as Map<String, dynamic>?)
          ?['videoInfoRes'] as Map<String, dynamic>?;
    } else if (loaderData.containsKey(notePageKey)) {
      videoInfoRes = (loaderData[notePageKey] as Map<String, dynamic>?)
          ?['videoInfoRes'] as Map<String, dynamic>?;
    }

    if (videoInfoRes == null) {
      _log('videoInfoRes为空（ttwid Cookie缺失或已失效）, videoId: $videoId');
      throw ParseException('videoInfoRes为空');
    }

    final itemList = videoInfoRes['item_list'] as List<dynamic>?;
    if (itemList == null || itemList.isEmpty) {
      _log('item_list为空, videoId: $videoId');
      throw ParseException('item_list为空');
    }

    final item = itemList.first as Map<String, dynamic>;
    final video = item['video'] as Map<String, dynamic>?;
    final playAddr = video?['play_addr'] as Map<String, dynamic>?;
    final urlList = playAddr?['url_list'] as List<dynamic>?;

    if (urlList == null || urlList.isEmpty) {
      _log('视频URL列表为空, videoId: $videoId');
      throw ParseException('视频URL列表为空');
    }

    // 获取无水印链接（将playwm替换为play）
    final videoUrl = (urlList.first as String).replaceAll('playwm', 'play');

    // 获取视频描述
    final desc =
        (item['desc'] as String?)?.trim().isNotEmpty == true
            ? (item['desc'] as String).trim()
            : 'douyin_$videoId';
    // 替换文件名中的非法字符
    final safeTitle = desc.replaceAll(RegExp(r'[\\/:*?"<>|]'), '_');

    // 获取作者信息
    final author = ((item['author'] as Map<String, dynamic>?)?['nickname']
            as String?) ??
        '';

    // 获取封面图
    final cover = video?['cover'] as Map<String, dynamic>?;
    final coverUrlList = cover?['url_list'] as List<dynamic>?;
    final coverUrl =
        (coverUrlList != null && coverUrlList.isNotEmpty)
            ? coverUrlList.first as String
            : '';

    return VideoInfo(
      videoId: videoId,
      title: safeTitle,
      downloadUrl: videoUrl,
      coverUrl: coverUrl,
      author: author,
      description: desc,
    );
  }

  void _log(String message) {
    developer.log(message, name: _tag);
  }
}

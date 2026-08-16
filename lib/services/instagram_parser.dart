import 'dart:developer' as developer;

import 'package:dio/dio.dart';

import 'package:douyin_kit_flutter/data/video_info.dart';
import 'package:douyin_kit_flutter/utils/link_parser.dart';

/// Instagram 视频解析服务
/// 通过 /embed/ 轻量页面提取视频直链（反爬较弱、结构稳定）：
///   1. og:video meta 标签
///   2. "video_url" JSON 字段
///   3. <video>/<source> 标签 src
class InstagramParser {
  static const String _tag = 'InstagramParser';

  static const String _userAgent =
      'Mozilla/5.0 (iPhone; CPU iPhone OS 17_2 like Mac OS X) AppleWebKit/605.1.15 '
      '(KHTML, like Gecko) EdgiOS/121.0.0277.107 Version/17.0 Mobile/15E148 Safari/604.1';

  final Dio _dio = Dio(BaseOptions(
    headers: {
      'User-Agent': _userAgent,
      'Accept':
          'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
      'Accept-Language': 'zh-CN,zh;q=0.9,en;q=0.8',
    },
    followRedirects: true,
    receiveTimeout: const Duration(seconds: 30),
    sendTimeout: const Duration(seconds: 30),
  ));

  /// 解析 Instagram 分享文本，返回视频信息
  Future<VideoInfo> parse(String shareText) async {
    final link = LinkParser.extractShareLink(shareText);
    final shortcode = link == null
        ? null
        : LinkParser.extractInstagramShortcode(link);
    if (shortcode == null) {
      throw Exception('无法识别的Instagram链接');
    }

    // 依次尝试 reel / p 两种 embed 地址
    String html = '';
    for (final path in ['reel', 'p']) {
      final url = 'https://www.instagram.com/$path/$shortcode/embed/';
      try {
        final resp = await _dio.get<String>(
          url,
          options: Options(responseType: ResponseType.plain),
        );
        final body = resp.data ?? '';
        if (body.contains('video') || body.contains('og:video')) {
          html = body;
          break;
        }
        html = body.isNotEmpty ? html : body;
      } catch (e) {
        developer.log('请求embed页失败($path): $e', name: _tag);
      }
    }

    if (html.isEmpty) {
      throw Exception('无法访问Instagram（请确认网络可访问Instagram）');
    }

    final videoUrl = _extractVideoUrl(html);
    if (videoUrl == null) {
      developer.log('未找到视频地址, HTML片段: ${html.substring(0, html.length < 500 ? html.length : 500)}',
          name: _tag);
      throw Exception('解析失败：页面中未找到视频地址（该内容可能需要登录才能查看）');
    }

    final title = _extractMeta(html, 'og:title') ?? 'Instagram视频 $shortcode';
    final coverUrl = _extractMeta(html, 'og:image') ?? '';
    final author = _extractAuthor(html);

    developer.log(
        'Instagram解析成功: shortcode=$shortcode, title=$title, author=$author',
        name: _tag);

    return VideoInfo(
      videoId: 'ins_$shortcode',
      title: title,
      author: author,
      coverUrl: coverUrl,
      downloadUrl: videoUrl,
    );
  }

  /// 多策略提取视频直链
  String? _extractVideoUrl(String html) {
    // 1. og:video meta（content 与 property 顺序不固定，两种都试）
    final ogPatterns = [
      RegExp(r'<meta[^>]+property="og:video(?::url)?"[^>]+content="([^"]+)"'),
      RegExp(r'<meta[^>]+content="([^"]+)"[^>]+property="og:video(?::url)?"'),
    ];
    for (final p in ogPatterns) {
      final m = p.firstMatch(html);
      final url = m?.group(1);
      if (url != null && url.contains('http')) return _unescape(url);
    }

    // 2. JSON 字段 "video_url":"..."
    final jsonPattern = RegExp(r'"video_url"\s*:\s*"([^"]+)"');
    final jm = jsonPattern.firstMatch(html);
    if (jm != null) {
      final url = _unescape(jm.group(1)!);
      if (url.startsWith('http')) return url;
    }

    // 3. <video>/<source> 标签的 src（cdninstagram 域名优先）
    final srcPattern = RegExp(r'(?:<video|<source)[^>]+src="([^"]+)"');
    String? fallback;
    for (final m in srcPattern.allMatches(html)) {
      final url = _unescape(m.group(1)!);
      if (!url.startsWith('http')) continue;
      if (url.contains('cdninstagram')) return url;
      fallback ??= url;
    }
    return fallback;
  }

  /// 提取 og:xxx meta 内容
  String? _extractMeta(String html, String property) {
    final patterns = [
      RegExp('<meta[^>]+property="$property"[^>]+content="([^"]*)"'),
      RegExp('<meta[^>]+content="([^"]*)"[^>]+property="$property"'),
    ];
    for (final p in patterns) {
      final m = p.firstMatch(html);
      if (m != null) return _unescape(m.group(1)!);
    }
    return null;
  }

  /// 提取作者名（embed 页头部用户名链接或 JSON 字段）
  String _extractAuthor(String html) {
    final jsonPattern = RegExp(r'"username"\s*:\s*"([^"]+)"');
    final jm = jsonPattern.firstMatch(html);
    if (jm != null) return _unescape(jm.group(1)!);

    final linkPattern =
        RegExp(r'instagram\.com/([A-Za-z0-9_.]+)["/?]');
    for (final m in linkPattern.allMatches(html)) {
      final name = m.group(1)!;
      // 排除路径关键字
      if (['reel', 'reels', 'p', 'tv', 'embed', 'about', 'explore']
          .contains(name)) {
        continue;
      }
      return name;
    }
    return '';
  }

  /// 还原 HTML/JSON 转义字符
  String _unescape(String s) {
    return s
        .replaceAll(r'\/', '/')
        .replaceAll('&amp;', '&')
        .replaceAll('&quot;', '"')
        .replaceAll('&#039;', "'")
        .replaceAll('&lt;', '<')
        .replaceAll('&gt;', '>');
  }
}

/// 链接解析工具
class LinkParser {
  LinkParser._();

  static final RegExp _urlPattern = RegExp(
    r'https?://(?:[a-zA-Z]|[0-9]|[$-_@.&+]|[!*(),]|(?:%[0-9a-fA-F][0-9a-fA-F]))+',
  );

  /// 从文本中提取抖音分享链接
  static String? extractShareLink(String text) {
    final match = _urlPattern.firstMatch(text);
    return match?.group(0);
  }

  /// 验证是否为有效的抖音链接
  static bool isValidDouyinLink(String text) {
    final link = extractShareLink(text);
    if (link == null) return false;
    return link.contains('douyin.com') || link.contains('iesdouyin.com');
  }
}

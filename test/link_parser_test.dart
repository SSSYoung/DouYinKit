import 'package:douyin_kit_flutter/utils/link_parser.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('extractShareLink', () {
    test('从分享文本中提取短链', () {
      const text =
          '0.58 复制打开抖音，看看【斜阳里的作品】深圳当年无缘接入港珠澳大桥 🌊... '
          'https://v.douyin.com/tJqeWvcgDTQ/ 04/22 xSl:/ :7pm p@q.eo';
      expect(LinkParser.extractShareLink(text),
          'https://v.douyin.com/tJqeWvcgDTQ/');
    });

    test('无链接时返回null', () {
      expect(LinkParser.extractShareLink('这是一段没有链接的文本'), isNull);
    });
  });

  group('isValidDouyinLink', () {
    test('v.douyin.com 短链有效', () {
      expect(LinkParser.isValidDouyinLink('https://v.douyin.com/abc/'), isTrue);
    });

    test('www.douyin.com/video 链接有效', () {
      expect(
          LinkParser.isValidDouyinLink(
              'https://www.douyin.com/video/7674103066735904230'),
          isTrue);
    });

    test('非抖音链接无效', () {
      expect(LinkParser.isValidDouyinLink('https://www.bilibili.com/x'),
          isFalse);
    });

    test('无链接文本无效', () {
      expect(LinkParser.isValidDouyinLink('随便一段文字'), isFalse);
    });
  });

  group('Instagram链接', () {
    test('isInstagramLink 识别 reel 链接', () {
      expect(
          LinkParser.isInstagramLink(
              'https://www.instagram.com/reel/DbwHwkES-Bl/?igsh=c3F0Y3Z5dnBoZDRs'),
          isTrue);
    });

    test('isInstagramLink 拒绝抖音链接', () {
      expect(LinkParser.isInstagramLink('https://v.douyin.com/abc/'), isFalse);
    });

    test('extractInstagramShortcode 提取 reel shortcode', () {
      expect(
          LinkParser.extractInstagramShortcode(
              'https://www.instagram.com/reel/DbwHwkES-Bl/?igsh=x'),
          'DbwHwkES-Bl');
    });

    test('extractInstagramShortcode 支持 p/tv 路径', () {
      expect(LinkParser.extractInstagramShortcode(
              'https://www.instagram.com/p/AbCd123_-x/'),
          'AbCd123_-x');
      expect(LinkParser.extractInstagramShortcode(
              'https://www.instagram.com/tv/XyZ_9/'),
          'XyZ_9');
    });
  });
}

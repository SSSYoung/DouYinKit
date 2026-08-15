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
}

@Timeout(Duration(minutes: 2))
library;

import 'package:douyin_kit_flutter/services/video_parser.dart';
import 'package:flutter_test/flutter_test.dart';

/// 网络集成测试：依赖抖音服务端真实响应
/// 抖音页面结构可能随时变化，此测试用于回归验证解析链路
void main() {
  test('解析真实分享链接获取视频信息', () async {
    const shareText =
        '0.58 复制打开抖音，看看【斜阳里的作品】深圳当年无缘接入港珠澳大桥，它如何突围珠江口？ 🌊... '
        'https://v.douyin.com/tJqeWvcgDTQ/ 04/22 xSl:/ :7pm p@q.eo';

    final parser = VideoParser();
    final info = await parser.parseShareUrl(shareText);

    expect(info.videoId, isNotEmpty);
    expect(info.title, isNotEmpty);
    expect(info.downloadUrl, contains('play'));
    expect(info.downloadUrl, isNot(contains('playwm')));
    expect(info.author, isNotEmpty);

    // ignore: avoid_print
    print('解析结果: $info');
    // ignore: avoid_print
    print('下载地址: ${info.downloadUrl}');
  });
}

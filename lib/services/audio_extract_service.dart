import 'dart:developer' as developer;
import 'dart:io';

import 'package:dio/dio.dart';
import 'package:flutter/services.dart';
import 'package:path_provider/path_provider.dart';

import 'package:douyin_kit_flutter/data/video_info.dart';

/// 音频提取服务（对应 Android 版 AudioExtractService）
/// 下载视频到临时文件 → 通过平台通道调用原生API提取音轨：
///   Android: MediaExtractor + MediaMuxer
///   iOS: AVAssetExportSession
/// 提取结果保存到应用文档目录（iOS沙盒/Android应用目录）
class AudioExtractService {
  static const String _tag = 'AudioExtractService';

  static const MethodChannel _channel =
      MethodChannel('com.young.douyinkit/audio_extract');

  static const String _userAgent =
      'Mozilla/5.0 (iPhone; CPU iPhone OS 17_2 like Mac OS X) AppleWebKit/605.1.15 '
      '(KHTML, like Gecko) EdgiOS/121.0.0277.107 Version/17.0 Mobile/15E148 Safari/604.1';

  final Dio _dio = Dio(BaseOptions(
    headers: {'User-Agent': _userAgent},
    followRedirects: true,
    receiveTimeout: const Duration(minutes: 10),
  ));

  /// 从视频URL下载并提取音频
  /// [progressCallback] 进度回调 (已完成量, 总量)
  /// 返回提取后的音频文件路径
  Future<String> extractAudioFromUrl(
    VideoInfo videoInfo,
    void Function(int progress, int total) progressCallback,
  ) async {
    final tempDir = await getTemporaryDirectory();
    final tempVideoFile = File('${tempDir.path}/temp_${videoInfo.videoId}.mp4');
    if (tempVideoFile.existsSync()) tempVideoFile.deleteSync();

    try {
      // 1. 下载视频到临时文件
      await _dio.download(
        videoInfo.downloadUrl,
        tempVideoFile.path,
        onReceiveProgress: (downloaded, total) =>
            progressCallback(downloaded, total),
      );

      if (!tempVideoFile.existsSync() || tempVideoFile.lengthSync() == 0) {
        throw Exception('下载的视频文件为空');
      }

      // 2. 原生提取音频
      final audioPath = await _extractAudioFromFile(
        tempVideoFile.path,
        videoInfo,
      );
      progressCallback(1, 1);

      return audioPath;
    } on PlatformException catch (e) {
      developer.log('原生提取音频失败: ${e.message}', name: _tag);
      throw Exception(e.message ?? '音频提取失败');
    } finally {
      // 3. 清理临时视频文件
      try {
        if (tempVideoFile.existsSync()) tempVideoFile.deleteSync();
      } catch (_) {}
    }
  }

  /// 调用平台通道提取音频，输出到应用文档目录
  Future<String> _extractAudioFromFile(
    String videoPath,
    VideoInfo videoInfo,
  ) async {
    final docsDir = await getApplicationDocumentsDirectory();
    final audioDir = Directory('${docsDir.path}/DouYinAudio');
    if (!audioDir.existsSync()) audioDir.createSync(recursive: true);

    // 文件名：使用清洗后的标题，重名时加序号
    var baseName = videoInfo.title;
    if (baseName.length > 30) baseName = baseName.substring(0, 30);
    var audioFile = File('${audioDir.path}/$baseName.m4a');
    var counter = 1;
    while (audioFile.existsSync()) {
      audioFile = File('${audioDir.path}/${baseName}_$counter.m4a');
      counter++;
    }

    await _channel.invokeMethod('extractAudio', {
      'videoPath': videoPath,
      'outputPath': audioFile.path,
    });

    if (!audioFile.existsSync() || audioFile.lengthSync() == 0) {
      throw Exception('生成的音频文件为空');
    }

    developer.log('音频提取成功: ${audioFile.path}', name: _tag);
    return audioFile.path;
  }
}

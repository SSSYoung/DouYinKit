import 'dart:developer' as developer;
import 'dart:io';

import 'package:dio/dio.dart';
import 'package:path_provider/path_provider.dart';
import 'package:photo_manager/photo_manager.dart';

import 'package:douyin_kit_flutter/data/video_info.dart';

/// 视频下载服务（对应 Android 版 DownloadService）
/// 先下载到应用临时目录，再通过 photo_manager 保存到系统相册，双端统一
class DownloadService {
  static const String _tag = 'DouYinDownload';

  static const String _userAgent =
      'Mozilla/5.0 (iPhone; CPU iPhone OS 17_2 like Mac OS X) AppleWebKit/605.1.15 '
      '(KHTML, like Gecko) EdgiOS/121.0.0277.107 Version/17.0 Mobile/15E148 Safari/604.1';

  final Dio _dio = Dio(BaseOptions(
    headers: {'User-Agent': _userAgent},
    followRedirects: true,
    receiveTimeout: const Duration(minutes: 10),
  ));

  /// 下载视频并保存到相册
  /// [progressCallback] 进度回调 (已下载字节数, 总字节数)，总字节数可能为 -1
  /// 返回展示用的保存路径
  Future<String> downloadVideo(
    VideoInfo videoInfo,
    void Function(int downloaded, int total) progressCallback,
  ) async {
    // 1. 下载到临时目录
    final tempDir = await getTemporaryDirectory();
    final tempFile = File('${tempDir.path}/${videoInfo.videoId}.mp4');
    if (tempFile.existsSync()) tempFile.deleteSync();

    try {
      await _dio.download(
        videoInfo.downloadUrl,
        tempFile.path,
        onReceiveProgress: progressCallback,
      );
    } on DioException catch (e) {
      developer.log('下载失败: $e', name: _tag);
      throw Exception('下载失败: ${e.response?.statusCode ?? e.message}');
    }

    if (!tempFile.existsSync() || tempFile.lengthSync() == 0) {
      throw Exception('下载的文件为空');
    }

    // 2. 保存到系统相册（Android: Movies/DouYinVideos；iOS: 相册）
    final savedPath = await _saveVideoToGallery(tempFile, videoInfo.videoId);

    // 3. 清理临时文件
    try {
      tempFile.deleteSync();
    } catch (_) {}

    return savedPath;
  }

  Future<String> _saveVideoToGallery(File file, String videoId) async {
    // 请求相册写入权限
    final PermissionState ps = await PhotoManager.requestPermissionExtend();
    if (!ps.hasAccess) {
      throw Exception('没有相册访问权限，请在系统设置中授权');
    }

    final asset = await PhotoManager.editor.saveVideo(
      file,
      title: 'douyin_$videoId',
      relativePath: 'Movies/DouYinVideos', // 仅Android生效
    );

    final assetFile = await asset.file;
    return assetFile?.path ?? '相册/DouYinVideos/douyin_$videoId.mp4';
  }

  /// 获取文件大小（字节）
  static int fileSizeOf(String path) {
    final file = File(path);
    return file.existsSync() ? file.lengthSync() : 0;
  }
}

import 'dart:io';

import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'package:douyin_kit_flutter/data/history_database.dart';
import 'package:douyin_kit_flutter/data/video_info.dart';
import 'package:douyin_kit_flutter/providers/app_providers.dart';
import 'package:douyin_kit_flutter/providers/history_provider.dart';
import 'package:douyin_kit_flutter/utils/link_parser.dart';

/// 下载流程阶段（对应 Android 版 UiState）
enum DownloadPhase { idle, parsing, parsed, downloading, complete, error }

class DownloadUiState {
  final DownloadPhase phase;
  final VideoInfo? videoInfo;
  final int progress; // 0-100
  final String message;
  final String filePath;
  final String error;

  const DownloadUiState({
    this.phase = DownloadPhase.idle,
    this.videoInfo,
    this.progress = 0,
    this.message = '',
    this.filePath = '',
    this.error = '',
  });

  DownloadUiState copyWith({
    DownloadPhase? phase,
    VideoInfo? videoInfo,
    int? progress,
    String? message,
    String? filePath,
    String? error,
  }) {
    return DownloadUiState(
      phase: phase ?? this.phase,
      videoInfo: videoInfo ?? this.videoInfo,
      progress: progress ?? this.progress,
      message: message ?? this.message,
      filePath: filePath ?? this.filePath,
      error: error ?? this.error,
    );
  }
}

/// 视频下载控制器：解析 → 用户确认后下载 → 保存相册 → 写历史
class VideoDownloadController extends AutoDisposeNotifier<DownloadUiState> {
  @override
  DownloadUiState build() => const DownloadUiState();

  /// 第一步：仅解析链接，成功后停在 parsed 阶段等待用户确认下载
  Future<void> parse(String shareText) async {
    if (!LinkParser.isValidDouyinLink(shareText) &&
        !LinkParser.isInstagramLink(shareText)) {
      state = const DownloadUiState(
        phase: DownloadPhase.error,
        error: '请输入有效的抖音/Instagram分享链接',
      );
      return;
    }

    try {
      state = state.copyWith(
        phase: DownloadPhase.parsing,
        message: '正在解析链接...',
        progress: 0,
        error: '',
        filePath: '',
      );

      final videoInfo = LinkParser.isInstagramLink(shareText)
          ? await ref.read(instagramParserProvider).parse(shareText)
          : await ref.read(videoParserProvider).parseShareUrl(shareText);

      state = state.copyWith(
        phase: DownloadPhase.parsed,
        videoInfo: videoInfo,
        message: '解析成功',
      );
    } catch (e) {
      state = state.copyWith(
        phase: DownloadPhase.error,
        error: e.toString().replaceFirst('Exception: ', ''),
      );
    }
  }

  /// 第二步：解析成功后用户点击下载才开始下载（完成后也可重新下载）
  Future<void> startDownload() async {
    final videoInfo = state.videoInfo;
    if (videoInfo == null ||
        (state.phase != DownloadPhase.parsed &&
            state.phase != DownloadPhase.complete)) {
      return;
    }
    try {
      await _download(videoInfo);
    } catch (e) {
      state = state.copyWith(
        phase: DownloadPhase.error,
        error: e.toString().replaceFirst('Exception: ', ''),
      );
    }
  }

  Future<void> _download(VideoInfo videoInfo) async {
    state = state.copyWith(
      phase: DownloadPhase.downloading,
      message: '正在下载...',
      progress: 0,
      error: '',
    );

    final downloadService = ref.read(downloadServiceProvider);
    final savedPath = await downloadService.downloadVideo(
      videoInfo,
      (downloaded, total) {
        if (total > 0) {
          final percent = (downloaded * 100 ~/ total).clamp(0, 100);
          if (percent != state.progress) {
            state = state.copyWith(progress: percent);
          }
        }
      },
    );

    final fileSize = File(savedPath).existsSync()
        ? File(savedPath).lengthSync()
        : 0;
    await ref.read(historyDbProvider).insert(DownloadHistory(
          videoId: videoInfo.videoId,
          title: videoInfo.title,
          author: videoInfo.author,
          coverUrl: videoInfo.coverUrl,
          filePath: savedPath,
          fileSize: fileSize,
          contentType: 'VIDEO',
        ));
    ref.read(historyListProvider.notifier).refresh();

    state = state.copyWith(
      phase: DownloadPhase.complete,
      progress: 100,
      filePath: savedPath,
      message: '下载完成',
    );
  }

  void clearError() {
    if (state.phase == DownloadPhase.error) {
      state = DownloadUiState(videoInfo: state.videoInfo);
    }
  }

  void reset() {
    state = const DownloadUiState();
  }
}

final videoDownloadProvider =
    NotifierProvider.autoDispose<VideoDownloadController, DownloadUiState>(
        VideoDownloadController.new);

import 'dart:io';

import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'package:douyin_kit_flutter/data/history_database.dart';
import 'package:douyin_kit_flutter/data/video_info.dart';
import 'package:douyin_kit_flutter/providers/app_providers.dart';
import 'package:douyin_kit_flutter/providers/history_provider.dart';
import 'package:douyin_kit_flutter/utils/link_parser.dart';

/// 音频提取流程阶段
enum AudioPhase { idle, parsing, parsed, extracting, complete, error }

class AudioExtractUiState {
  final AudioPhase phase;
  final VideoInfo? videoInfo;
  final int progress; // 0-100
  final String message;
  final String audioPath;
  final String error;

  const AudioExtractUiState({
    this.phase = AudioPhase.idle,
    this.videoInfo,
    this.progress = 0,
    this.message = '',
    this.audioPath = '',
    this.error = '',
  });

  AudioExtractUiState copyWith({
    AudioPhase? phase,
    VideoInfo? videoInfo,
    int? progress,
    String? message,
    String? audioPath,
    String? error,
  }) {
    return AudioExtractUiState(
      phase: phase ?? this.phase,
      videoInfo: videoInfo ?? this.videoInfo,
      progress: progress ?? this.progress,
      message: message ?? this.message,
      audioPath: audioPath ?? this.audioPath,
      error: error ?? this.error,
    );
  }
}

/// 音频提取控制器：解析 → 用户确认后下载视频并提取音频 → 写历史
class AudioExtractController
    extends AutoDisposeNotifier<AudioExtractUiState> {
  @override
  AudioExtractUiState build() => const AudioExtractUiState();

  /// 第一步：仅解析链接，成功后停在 parsed 阶段等待用户确认提取
  Future<void> parse(String shareText) async {
    if (!LinkParser.isValidDouyinLink(shareText) &&
        !LinkParser.isInstagramLink(shareText)) {
      state = const AudioExtractUiState(
        phase: AudioPhase.error,
        error: '请输入有效的抖音/Instagram分享链接',
      );
      return;
    }

    try {
      state = state.copyWith(
        phase: AudioPhase.parsing,
        message: '正在解析链接...',
        progress: 0,
        error: '',
        audioPath: '',
      );

      final videoInfo = LinkParser.isInstagramLink(shareText)
          ? await ref.read(instagramParserProvider).parse(shareText)
          : await ref.read(videoParserProvider).parseShareUrl(shareText);

      state = state.copyWith(
        phase: AudioPhase.parsed,
        videoInfo: videoInfo,
        message: '解析成功',
      );
    } catch (e) {
      state = state.copyWith(
        phase: AudioPhase.error,
        error: e.toString().replaceFirst('Exception: ', ''),
      );
    }
  }

  /// 第二步：解析成功后用户点击提取才开始下载+提取（完成后也可重新提取）
  Future<void> startExtract() async {
    final videoInfo = state.videoInfo;
    if (videoInfo == null ||
        (state.phase != AudioPhase.parsed &&
            state.phase != AudioPhase.complete)) {
      return;
    }
    try {
      await _extract(videoInfo);
    } catch (e) {
      state = state.copyWith(
        phase: AudioPhase.error,
        error: e.toString().replaceFirst('Exception: ', ''),
      );
    }
  }

  Future<void> _extract(VideoInfo videoInfo) async {
    state = state.copyWith(
      phase: AudioPhase.extracting,
      message: '正在下载并提取音频...',
      progress: 0,
      error: '',
    );

    final service = ref.read(audioExtractServiceProvider);
    final audioPath = await service.extractAudioFromUrl(
      videoInfo,
      (progress, total) {
        if (total > 0) {
          final percent = (progress * 100 ~/ total).clamp(0, 100);
          if (percent != state.progress) {
            state = state.copyWith(progress: percent);
          }
        }
      },
    );

    final fileSize = File(audioPath).existsSync()
        ? File(audioPath).lengthSync()
        : 0;
    await ref.read(historyDbProvider).insert(DownloadHistory(
          videoId: videoInfo.videoId,
          title: videoInfo.title,
          author: videoInfo.author,
          coverUrl: videoInfo.coverUrl,
          filePath: audioPath,
          fileSize: fileSize,
          contentType: 'AUDIO',
        ));
    ref.read(historyListProvider.notifier).refresh();

    state = state.copyWith(
      phase: AudioPhase.complete,
      progress: 100,
      audioPath: audioPath,
      message: '音频提取完成',
    );
  }

  void reset() {
    state = const AudioExtractUiState();
  }
}

final audioExtractProvider = NotifierProvider.autoDispose<
    AudioExtractController, AudioExtractUiState>(AudioExtractController.new);

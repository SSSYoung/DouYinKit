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

/// 音频提取控制器：解析 → 下载视频 → ffmpeg提取音频 → 写历史
class AudioExtractController
    extends AutoDisposeNotifier<AudioExtractUiState> {
  @override
  AudioExtractUiState build() => const AudioExtractUiState();

  Future<void> parseAndExtract(String shareText) async {
    if (!LinkParser.isValidDouyinLink(shareText)) {
      state = const AudioExtractUiState(
        phase: AudioPhase.error,
        error: '请输入有效的抖音分享链接',
      );
      return;
    }

    try {
      // 1. 解析
      state = state.copyWith(
        phase: AudioPhase.parsing,
        message: '正在解析链接...',
        progress: 0,
        error: '',
        audioPath: '',
      );

      final parser = ref.read(videoParserProvider);
      final videoInfo = await parser.parseShareUrl(shareText);

      state = state.copyWith(
        phase: AudioPhase.parsed,
        videoInfo: videoInfo,
        message: '解析成功，开始提取音频...',
      );

      // 2. 下载+提取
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

    // 3. 写入历史记录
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

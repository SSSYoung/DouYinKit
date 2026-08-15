import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:just_audio/just_audio.dart';

import 'package:douyin_kit_flutter/providers/audio_extract_provider.dart';
import 'package:douyin_kit_flutter/theme/app_theme.dart';
import 'package:douyin_kit_flutter/ui/widgets/glass_card.dart';
import 'package:douyin_kit_flutter/ui/widgets/link_input.dart';

/// 音频提取页（对应 Android 版 AudioExtractActivity）
class AudioExtractPage extends ConsumerStatefulWidget {
  const AudioExtractPage({super.key});

  @override
  ConsumerState<AudioExtractPage> createState() => _AudioExtractPageState();
}

class _AudioExtractPageState extends ConsumerState<AudioExtractPage> {
  final _linkController = TextEditingController();
  final _player = AudioPlayer();

  @override
  void dispose() {
    _player.dispose();
    _linkController.dispose();
    super.dispose();
  }

  Future<void> _playAudio(String path) async {
    try {
      await _player.setFilePath(path);
      await _player.play();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text('播放失败: $e')),
        );
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final state = ref.watch(audioExtractProvider);
    final busy = state.phase == AudioPhase.parsing ||
        state.phase == AudioPhase.extracting;

    // 两步式流程：先解析，解析成功后才出现提取按钮
    final parsed =
        state.phase == AudioPhase.parsed || state.phase == AudioPhase.complete;
    final buttonText = switch (state.phase) {
      AudioPhase.parsed => '提取音频',
      AudioPhase.complete => '重新提取',
      AudioPhase.parsing => '解析中...',
      AudioPhase.extracting => '提取中...',
      _ => '解析视频',
    };

    return GradientScaffold(
      title: '音频提取',
      body: ListView(
        padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
        children: [
          LinkInputField(controller: _linkController, enabled: !busy),
          const SizedBox(height: 16),
          PrimaryButton(
            text: buttonText,
            loading: busy,
            onPressed: () {
              FocusScope.of(context).unfocus();
              _player.stop();
              final notifier = ref.read(audioExtractProvider.notifier);
              if (parsed) {
                notifier.startExtract();
              } else {
                notifier.parse(_linkController.text.trim());
              }
            },
          ),
          const SizedBox(height: 20),

          // 解析中
          if (state.phase == AudioPhase.parsing)
            const ProgressSection(
              progress: 0,
              message: '正在解析链接...',
              indeterminate: true,
            ),

          // 视频信息卡片
          if (state.videoInfo != null && state.phase != AudioPhase.parsing) ...[
            VideoInfoCard(videoInfo: state.videoInfo!),
            const SizedBox(height: 16),
          ],

          // 提取中
          if (state.phase == AudioPhase.extracting)
            ProgressSection(
              progress: state.progress,
              message: '正在下载并提取音频',
            ),

          // 完成：显示播放器
          if (state.phase == AudioPhase.complete) ...[
            SuccessBox(
              message: '音频提取完成',
              subMessage: state.audioPath,
            ),
            const SizedBox(height: 12),
            GlassCard(
              child: Row(
                children: [
                  // 封面
                  if (state.videoInfo != null &&
                      state.videoInfo!.coverUrl.isNotEmpty)
                    ClipRRect(
                      borderRadius: BorderRadius.circular(8),
                      child: _buildCover(state.videoInfo!.coverUrl),
                    ),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          state.videoInfo?.title ?? '提取的音频',
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(
                              color: Colors.white, fontSize: 13),
                        ),
                        const SizedBox(height: 8),
                        StreamBuilder<PlayerState>(
                          stream: _player.playerStateStream,
                          builder: (context, snapshot) {
                            final playing =
                                snapshot.data?.playing ?? false;
                            return Row(
                              children: [
                                IconButton(
                                  onPressed: () => playing
                                      ? _player.pause()
                                      : _playAudio(state.audioPath),
                                  style: IconButton.styleFrom(
                                    backgroundColor: AppColors.iconOrange,
                                    foregroundColor: Colors.white,
                                  ),
                                  icon: Icon(
                                    playing
                                        ? Icons.pause_rounded
                                        : Icons.play_arrow_rounded,
                                    size: 28,
                                  ),
                                ),
                                const SizedBox(width: 8),
                                Text(
                                  playing ? '播放中...' : '点击播放试听',
                                  style: const TextStyle(
                                    color: AppColors.textSecondary,
                                    fontSize: 12,
                                  ),
                                ),
                              ],
                            );
                          },
                        ),
                      ],
                    ),
                  ),
                ],
              ),
            ),
          ],

          // 错误
          if (state.phase == AudioPhase.error)
            ErrorBox(
              message: state.error,
              onTap: () =>
                  ref.read(audioExtractProvider.notifier).reset(),
            ),
        ],
      ),
    );
  }

  Widget _buildCover(String url) {
    return SizedBox(
      width: 56,
      height: 56,
      child: Image.network(
        url,
        fit: BoxFit.cover,
        errorBuilder: (_, __, ___) => Container(
          color: AppColors.toolCardBg,
          child: const Icon(Icons.music_note,
              color: AppColors.textTertiary, size: 24),
        ),
      ),
    );
  }
}

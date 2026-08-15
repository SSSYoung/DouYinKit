import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'package:douyin_kit_flutter/providers/video_download_provider.dart';
import 'package:douyin_kit_flutter/theme/app_theme.dart';
import 'package:douyin_kit_flutter/ui/widgets/glass_card.dart';
import 'package:douyin_kit_flutter/ui/widgets/link_input.dart';

/// 视频下载页（对应 Android 版 VideoDownloadActivity）
class VideoDownloadPage extends ConsumerStatefulWidget {
  const VideoDownloadPage({super.key});

  @override
  ConsumerState<VideoDownloadPage> createState() => _VideoDownloadPageState();
}

class _VideoDownloadPageState extends ConsumerState<VideoDownloadPage> {
  final _linkController = TextEditingController();

  @override
  void dispose() {
    _linkController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final state = ref.watch(videoDownloadProvider);
    final busy = state.phase == DownloadPhase.parsing ||
        state.phase == DownloadPhase.downloading;

    // 两步式流程：先解析，解析成功后才出现下载按钮
    final parsed = state.phase == DownloadPhase.parsed ||
        state.phase == DownloadPhase.complete;
    final buttonText = switch (state.phase) {
      DownloadPhase.parsed => '下载视频',
      DownloadPhase.complete => '重新下载',
      DownloadPhase.parsing => '解析中...',
      DownloadPhase.downloading => '下载中...',
      _ => '解析视频',
    };

    return GradientScaffold(
      title: '视频提取',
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
              final notifier = ref.read(videoDownloadProvider.notifier);
              if (parsed) {
                notifier.startDownload();
              } else {
                notifier.parse(_linkController.text.trim());
              }
            },
          ),
          const SizedBox(height: 20),

          // 解析中
          if (state.phase == DownloadPhase.parsing)
            const ProgressSection(
              progress: 0,
              message: '正在解析链接...',
              indeterminate: true,
            ),

          // 视频信息卡片
          if (state.videoInfo != null &&
              state.phase != DownloadPhase.parsing) ...[
            VideoInfoCard(videoInfo: state.videoInfo!),
            const SizedBox(height: 16),
          ],

          // 下载中
          if (state.phase == DownloadPhase.downloading)
            ProgressSection(
              progress: state.progress,
              message: '正在下载',
            ),

          // 完成
          if (state.phase == DownloadPhase.complete)
            SuccessBox(
              message: '下载成功，已保存到相册',
              subMessage: state.filePath,
            ),

          // 错误
          if (state.phase == DownloadPhase.error) ...[
            ErrorBox(
              message: state.error,
              onTap: () =>
                  ref.read(videoDownloadProvider.notifier).clearError(),
            ),
            const SizedBox(height: 12),
            Text(
              '点击错误提示可清除',
              textAlign: TextAlign.center,
              style: TextStyle(
                color: AppColors.textTertiary.withValues(alpha: 0.6),
                fontSize: 11,
              ),
            ),
          ],
        ],
      ),
    );
  }
}

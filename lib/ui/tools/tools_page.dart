import 'package:flutter/material.dart';

import 'package:douyin_kit_flutter/theme/app_theme.dart';
import 'package:douyin_kit_flutter/ui/audio_extract/audio_extract_page.dart';
import 'package:douyin_kit_flutter/ui/video_download/video_download_page.dart';
import 'package:douyin_kit_flutter/ui/widgets/glass_card.dart';

/// 工具列表页（对应 Android 版 ToolsFragment）
class ToolsPage extends StatelessWidget {
  const ToolsPage({super.key});

  @override
  Widget build(BuildContext context) {
    return ListView(
      padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
      children: [
        // 标题区
        const Padding(
          padding: EdgeInsets.symmetric(vertical: 16),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(
                '抖音工具箱',
                style: TextStyle(
                  fontSize: 26,
                  fontWeight: FontWeight.bold,
                  color: Colors.white,
                ),
              ),
              SizedBox(height: 6),
              Text(
                '无水印下载 · 音频提取',
                style: TextStyle(fontSize: 14, color: AppColors.textSecondary),
              ),
            ],
          ),
        ),

        // 工具列表
        _ToolCard(
          title: '视频提取',
          description: '抖音/Instagram视频去水印下载',
          iconColor: AppColors.iconPurple,
          icon: Icons.play_arrow_rounded,
          onTap: () => Navigator.of(context).push(MaterialPageRoute(
            builder: (_) => const VideoDownloadPage(),
          )),
        ),
        const SizedBox(height: 12),
        _ToolCard(
          title: '音频提取',
          description: '抖音/Instagram视频提取音频',
          iconColor: AppColors.iconOrange,
          icon: Icons.music_note_rounded,
          onTap: () => Navigator.of(context).push(MaterialPageRoute(
            builder: (_) => const AudioExtractPage(),
          )),
        ),
        const SizedBox(height: 12),
        _ToolCard(
          title: '功能待开发',
          description: '敬请期待',
          iconColor: AppColors.iconPink,
          icon: Icons.fast_forward_rounded,
          enabled: false,
        ),
        const SizedBox(height: 12),
        _ToolCard(
          title: '功能待开发',
          description: '敬请期待',
          iconColor: AppColors.iconGreen,
          icon: Icons.calendar_today_rounded,
          enabled: false,
        ),
        const SizedBox(height: 12),
        _ToolCard(
          title: '功能待开发',
          description: '敬请期待',
          iconColor: AppColors.iconCyan,
          icon: Icons.camera_alt_rounded,
          enabled: false,
        ),
        const SizedBox(height: 12),
        _ToolCard(
          title: '功能待开发',
          description: '敬请期待',
          iconColor: AppColors.iconPurplePink,
          icon: Icons.explore_rounded,
          enabled: false,
        ),
      ],
    );
  }
}

class _ToolCard extends StatelessWidget {
  final String title;
  final String description;
  final Color iconColor;
  final IconData icon;
  final VoidCallback? onTap;
  final bool enabled;

  const _ToolCard({
    required this.title,
    required this.description,
    required this.iconColor,
    required this.icon,
    this.onTap,
    this.enabled = true,
  });

  @override
  Widget build(BuildContext context) {
    return GlassCard(
      onTap: enabled ? onTap : null,
      child: Row(
        children: [
          ToolIconBadge(
            color: enabled ? iconColor : AppColors.textTertiary,
            icon: icon,
          ),
          const SizedBox(width: 14),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  title,
                  style: const TextStyle(
                    fontSize: 16,
                    fontWeight: FontWeight.w600,
                    color: Colors.white,
                  ),
                ),
                const SizedBox(height: 4),
                Text(
                  description,
                  style: const TextStyle(
                    fontSize: 13,
                    color: AppColors.textSecondary,
                  ),
                ),
              ],
            ),
          ),
          Icon(
            Icons.chevron_right_rounded,
            color: enabled
                ? AppColors.textSecondary
                : AppColors.textTertiary.withValues(alpha: 0.5),
          ),
        ],
      ),
    );
  }
}

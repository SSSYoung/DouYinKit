import 'package:flutter/material.dart';
import 'package:cached_network_image/cached_network_image.dart';

import 'package:douyin_kit_flutter/data/video_info.dart';
import 'package:douyin_kit_flutter/theme/app_theme.dart';
import 'package:douyin_kit_flutter/ui/widgets/glass_card.dart';

/// 链接输入框（带发光边框，对应 bg_input_glow）
class LinkInputField extends StatelessWidget {
  final TextEditingController controller;
  final bool enabled;
  final String hintText;

  const LinkInputField({
    super.key,
    required this.controller,
    this.enabled = true,
    this.hintText = '粘贴抖音/Instagram分享链接...',
  });

  @override
  Widget build(BuildContext context) {
    return Container(
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(14),
        border: Border.all(color: AppColors.cyan500.withValues(alpha: 0.25)),
        boxShadow: [
          BoxShadow(
            color: AppColors.cyan500.withValues(alpha: 0.08),
            blurRadius: 16,
          ),
        ],
      ),
      child: TextField(
        controller: controller,
        enabled: enabled,
        maxLines: 3,
        style: const TextStyle(color: Colors.white, fontSize: 14),
        decoration: InputDecoration(
          hintText: hintText,
          hintStyle: const TextStyle(color: AppColors.textTertiary),
          filled: true,
          fillColor: Colors.white.withValues(alpha: 0.05),
          border: OutlineInputBorder(
            borderRadius: BorderRadius.circular(14),
            borderSide: BorderSide.none,
          ),
          contentPadding: const EdgeInsets.all(14),
        ),
      ),
    );
  }
}

/// 视频信息卡片（封面+标题+作者，对应 activity_video_download 的卡片）
class VideoInfoCard extends StatelessWidget {
  final VideoInfo videoInfo;

  const VideoInfoCard({super.key, required this.videoInfo});

  @override
  Widget build(BuildContext context) {
    return GlassCard(
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          // 封面
          ClipRRect(
            borderRadius: BorderRadius.circular(10),
            child: SizedBox(
              width: 88,
              height: 110,
              child: videoInfo.coverUrl.isNotEmpty
                  ? CachedNetworkImage(
                      imageUrl: videoInfo.coverUrl,
                      fit: BoxFit.cover,
                      placeholder: (_, __) => Container(
                        color: AppColors.toolCardBg,
                        child: const Icon(Icons.image_outlined,
                            color: AppColors.textTertiary),
                      ),
                      errorWidget: (_, __, ___) => Container(
                        color: AppColors.toolCardBg,
                        child: const Icon(Icons.broken_image_outlined,
                            color: AppColors.textTertiary),
                      ),
                    )
                  : Container(
                      color: AppColors.toolCardBg,
                      child: const Icon(Icons.image_outlined,
                          color: AppColors.textTertiary),
                    ),
            ),
          ),
          const SizedBox(width: 12),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  videoInfo.title,
                  maxLines: 3,
                  overflow: TextOverflow.ellipsis,
                  style: const TextStyle(
                    color: Colors.white,
                    fontSize: 14,
                    fontWeight: FontWeight.w500,
                    height: 1.4,
                  ),
                ),
                const SizedBox(height: 8),
                if (videoInfo.author.isNotEmpty)
                  Row(
                    children: [
                      const Icon(Icons.person_outline,
                          size: 14, color: AppColors.textSecondary),
                      const SizedBox(width: 4),
                      Expanded(
                        child: Text(
                          videoInfo.author,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(
                            color: AppColors.textSecondary,
                            fontSize: 12,
                          ),
                        ),
                      ),
                    ],
                  ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

/// 进度区（进度条+文案）
class ProgressSection extends StatelessWidget {
  final int progress;
  final String message;
  final bool indeterminate;

  const ProgressSection({
    super.key,
    required this.progress,
    required this.message,
    this.indeterminate = false,
  });

  @override
  Widget build(BuildContext context) {
    return Column(
      children: [
        ClipRRect(
          borderRadius: BorderRadius.circular(6),
          child: LinearProgressIndicator(
            value: indeterminate ? null : progress / 100,
            minHeight: 8,
            backgroundColor: Colors.white.withValues(alpha: 0.08),
            valueColor: const AlwaysStoppedAnimation(AppColors.cyan400),
          ),
        ),
        const SizedBox(height: 10),
        Text(
          indeterminate ? message : '$message $progress%',
          style: const TextStyle(color: AppColors.textSecondary, fontSize: 13),
        ),
      ],
    );
  }
}

/// 错误提示框（对应错误样式：红底红边）
class ErrorBox extends StatelessWidget {
  final String message;
  final VoidCallback? onTap;

  const ErrorBox({super.key, required this.message, this.onTap});

  @override
  Widget build(BuildContext context) {
    return GestureDetector(
      onTap: onTap,
      child: Container(
        width: double.infinity,
        padding: const EdgeInsets.all(12),
        decoration: BoxDecoration(
          color: AppColors.errorBg,
          borderRadius: BorderRadius.circular(12),
          border: Border.all(color: AppColors.errorBorder),
        ),
        child: Row(
          children: [
            const Icon(Icons.error_outline, color: AppColors.error, size: 18),
            const SizedBox(width: 8),
            Expanded(
              child: Text(
                message,
                style: const TextStyle(color: AppColors.error, fontSize: 13),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

/// 成功提示框
class SuccessBox extends StatelessWidget {
  final String message;
  final String subMessage;

  const SuccessBox({
    super.key,
    required this.message,
    this.subMessage = '',
  });

  @override
  Widget build(BuildContext context) {
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        color: AppColors.iconGreen.withValues(alpha: 0.1),
        borderRadius: BorderRadius.circular(12),
        border: Border.all(
            color: AppColors.iconGreen.withValues(alpha: 0.3)),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              const Icon(Icons.check_circle_outline,
                  color: AppColors.iconGreen, size: 18),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  message,
                  style: const TextStyle(
                      color: AppColors.iconGreen, fontSize: 13),
                ),
              ),
            ],
          ),
          if (subMessage.isNotEmpty) ...[
            const SizedBox(height: 6),
            Text(
              subMessage,
              maxLines: 2,
              overflow: TextOverflow.ellipsis,
              style: const TextStyle(
                  color: AppColors.textSecondary, fontSize: 11),
            ),
          ],
        ],
      ),
    );
  }
}

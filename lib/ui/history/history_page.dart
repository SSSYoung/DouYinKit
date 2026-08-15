import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:intl/intl.dart';
import 'package:cached_network_image/cached_network_image.dart';

import 'package:douyin_kit_flutter/data/history_database.dart';
import 'package:douyin_kit_flutter/providers/history_provider.dart';
import 'package:douyin_kit_flutter/theme/app_theme.dart';
import 'package:douyin_kit_flutter/ui/widgets/glass_card.dart';

/// 历史记录页（对应 Android 版 HistoryFragment）
class HistoryPage extends ConsumerWidget {
  const HistoryPage({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final historyAsync = ref.watch(historyListProvider);

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        // 标题区
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 16, 16, 8),
          child: Row(
            children: [
              const Expanded(
                child: Text(
                  '下载历史',
                  style: TextStyle(
                    fontSize: 24,
                    fontWeight: FontWeight.bold,
                    color: Colors.white,
                  ),
                ),
              ),
              historyAsync.maybeWhen(
                data: (items) => items.isEmpty
                    ? const SizedBox.shrink()
                    : TextButton(
                        onPressed: () => _confirmClearAll(context, ref),
                        child: const Text(
                          '清空',
                          style: TextStyle(color: AppColors.textSecondary),
                        ),
                      ),
                orElse: () => const SizedBox.shrink(),
              ),
            ],
          ),
        ),

        // 列表
        Expanded(
          child: historyAsync.when(
            loading: () => const Center(
              child: CircularProgressIndicator(color: AppColors.cyan400),
            ),
            error: (e, _) => Center(
              child: Text('加载失败: $e',
                  style: const TextStyle(color: AppColors.textSecondary)),
            ),
            data: (items) => items.isEmpty
                ? const _EmptyView()
                : ListView.separated(
                    padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
                    itemCount: items.length,
                    separatorBuilder: (_, __) => const SizedBox(height: 10),
                    itemBuilder: (context, index) =>
                        _HistoryItemCard(item: items[index]),
                  ),
          ),
        ),
      ],
    );
  }

  void _confirmClearAll(BuildContext context, WidgetRef ref) {
    showDialog(
      context: context,
      builder: (ctx) => AlertDialog(
        backgroundColor: AppColors.bgDarkSecondary,
        title: const Text('清空历史记录',
            style: TextStyle(color: Colors.white, fontSize: 16)),
        content: const Text('确定要清空所有下载历史吗？文件不会被删除。',
            style: TextStyle(color: AppColors.textSecondary, fontSize: 14)),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(ctx).pop(),
            child: const Text('取消'),
          ),
          TextButton(
            onPressed: () {
              Navigator.of(ctx).pop();
              ref.read(historyListProvider.notifier).clearAll();
            },
            child: const Text('清空', style: TextStyle(color: AppColors.btnRed)),
          ),
        ],
      ),
    );
  }
}

class _EmptyView extends StatelessWidget {
  const _EmptyView();

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(Icons.history_rounded,
              size: 64, color: AppColors.textTertiary.withValues(alpha: 0.4)),
          const SizedBox(height: 12),
          const Text(
            '暂无下载记录',
            style: TextStyle(color: AppColors.textSecondary, fontSize: 14),
          ),
        ],
      ),
    );
  }
}

class _HistoryItemCard extends ConsumerWidget {
  final DownloadHistory item;

  const _HistoryItemCard({required this.item});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final badgeColor = item.isAudio ? AppColors.iconOrange : AppColors.cyan500;
    final badgeText = item.isAudio ? '音频' : '视频';
    final timeText = DateFormat('MM-dd HH:mm')
        .format(DateTime.fromMillisecondsSinceEpoch(item.downloadTime));

    return Dismissible(
      key: ValueKey(item.id),
      direction: DismissDirection.endToStart,
      background: Container(
        alignment: Alignment.centerRight,
        padding: const EdgeInsets.only(right: 20),
        decoration: BoxDecoration(
          color: AppColors.btnRed.withValues(alpha: 0.2),
          borderRadius: BorderRadius.circular(16),
        ),
        child: const Icon(Icons.delete_outline, color: AppColors.btnRed),
      ),
      onDismissed: (_) =>
          ref.read(historyListProvider.notifier).remove(item),
      child: GlassCard(
        padding: const EdgeInsets.all(12),
        child: Row(
          children: [
            // 封面
            ClipRRect(
              borderRadius: BorderRadius.circular(8),
              child: SizedBox(
                width: 52,
                height: 52,
                child: item.coverUrl.isNotEmpty
                    ? CachedNetworkImage(
                        imageUrl: item.coverUrl,
                        fit: BoxFit.cover,
                        errorWidget: (_, __, ___) => _iconPlaceholder(),
                      )
                    : _iconPlaceholder(),
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      // 类型徽章（对应 bg_badge_video / bg_badge_audio）
                      Container(
                        padding: const EdgeInsets.symmetric(
                            horizontal: 6, vertical: 2),
                        decoration: BoxDecoration(
                          color: badgeColor.withValues(alpha: 0.15),
                          borderRadius: BorderRadius.circular(4),
                        ),
                        child: Text(
                          badgeText,
                          style: TextStyle(
                              color: badgeColor,
                              fontSize: 10,
                              fontWeight: FontWeight.w600),
                        ),
                      ),
                      const SizedBox(width: 8),
                      Expanded(
                        child: Text(
                          item.title,
                          maxLines: 1,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(
                              color: Colors.white, fontSize: 13),
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 6),
                  Text(
                    '${item.author} · $timeText · ${_formatSize(item.fileSize)}',
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: const TextStyle(
                        color: AppColors.textTertiary, fontSize: 11),
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _iconPlaceholder() => Container(
        color: AppColors.toolCardBg,
        child: Icon(
          item.isAudio ? Icons.music_note : Icons.video_library_outlined,
          color: AppColors.textTertiary,
          size: 22,
        ),
      );

  String _formatSize(int bytes) {
    if (bytes <= 0) return '';
    if (bytes < 1024 * 1024) return '${(bytes / 1024).toStringAsFixed(1)}KB';
    return '${(bytes / 1024 / 1024).toStringAsFixed(1)}MB';
  }
}

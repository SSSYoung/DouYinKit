import 'package:flutter/material.dart';

import 'package:douyin_kit_flutter/theme/app_theme.dart';
import 'package:douyin_kit_flutter/ui/widgets/glass_card.dart';

/// 我的页（对应 Android 版 ProfileFragment）
class ProfilePage extends StatelessWidget {
  const ProfilePage({super.key});

  @override
  Widget build(BuildContext context) {
    return ListView(
      padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
      children: [
        const Padding(
          padding: EdgeInsets.symmetric(vertical: 16),
          child: Text(
            '我的',
            style: TextStyle(
              fontSize: 26,
              fontWeight: FontWeight.bold,
              color: Colors.white,
            ),
          ),
        ),

        // 用户卡片
        GlassCard(
          child: Row(
            children: [
              Container(
                width: 56,
                height: 56,
                decoration: const BoxDecoration(
                  shape: BoxShape.circle,
                  gradient: LinearGradient(
                    colors: [AppColors.cyan500, AppColors.pink500],
                  ),
                ),
                child:
                    const Icon(Icons.person, color: Colors.white, size: 30),
              ),
              const SizedBox(width: 14),
              const Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    '本地用户',
                    style: TextStyle(
                      color: Colors.white,
                      fontSize: 16,
                      fontWeight: FontWeight.w600,
                    ),
                  ),
                  SizedBox(height: 4),
                  Text(
                    '所有数据仅保存在本机',
                    style: TextStyle(
                        color: AppColors.textSecondary, fontSize: 12),
                  ),
                ],
              ),
            ],
          ),
        ),
        const SizedBox(height: 12),

        // 关于
        GlassCard(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const Text(
                '关于',
                style: TextStyle(
                  color: Colors.white,
                  fontSize: 15,
                  fontWeight: FontWeight.w600,
                ),
              ),
              const SizedBox(height: 10),
              _InfoRow(label: '版本', value: 'Flutter 版 v1.0.0'),
              _InfoRow(label: '存储位置', value: '视频保存到系统相册'),
              _InfoRow(label: '音频位置', value: '应用内 DouYinAudio 目录'),
            ],
          ),
        ),
        const SizedBox(height: 12),

        // 免责声明
        Container(
          padding: const EdgeInsets.all(14),
          decoration: BoxDecoration(
            color: Colors.white.withValues(alpha: 0.04),
            borderRadius: BorderRadius.circular(12),
          ),
          child: const Text(
            '免责声明：本应用仅供学习研究使用，请下载您拥有版权或已获授权的内容。'
            '请遵守抖音服务条款和相关法律法规，禁止用于商业用途。',
            style: TextStyle(
              color: AppColors.textTertiary,
              fontSize: 11,
              height: 1.6,
            ),
          ),
        ),
      ],
    );
  }
}

class _InfoRow extends StatelessWidget {
  final String label;
  final String value;

  const _InfoRow({required this.label, required this.value});

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 4),
      child: Row(
        children: [
          SizedBox(
            width: 72,
            child: Text(
              label,
              style:
                  const TextStyle(color: AppColors.textTertiary, fontSize: 13),
            ),
          ),
          Expanded(
            child: Text(
              value,
              style: const TextStyle(
                  color: AppColors.textSecondary, fontSize: 13),
            ),
          ),
        ],
      ),
    );
  }
}

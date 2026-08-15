import 'package:flutter/material.dart';

/// 应用主题：复刻 Android 版深色玻璃拟态风格
class AppColors {
  AppColors._();

  // 深色主题背景
  static const bgDarkPrimary = Color(0xFF1A1F2E);
  static const bgDarkSecondary = Color(0xFF252B3D);
  static const bgGradientStart = Color(0xFF1A1F2E);
  static const bgGradientEnd = Color(0xFF2D1B3D);

  // 工具卡片背景
  static const toolCardBg = Color(0xFF2A2F42);

  // 文本
  static const textPrimary = Colors.white;
  static const textSecondary = Color(0xFFB0B0B0);
  static const textTertiary = Color(0xFF808080);

  // 按钮
  static const btnRed = Color(0xFFFF3B5C);
  static const btnRedDark = Color(0xFFCC2D47);

  // 工具图标背景色
  static const iconPurple = Color(0xFF6B46C1);
  static const iconOrange = Color(0xFFF97316);
  static const iconPink = Color(0xFFEC4899);
  static const iconGreen = Color(0xFF10B981);
  static const iconCyan = Color(0xFF06B6D4);
  static const iconPurplePink = Color(0xFFA855F7);

  // Cyan / Pink 强调色
  static const cyan500 = Color(0xFF06B6D4);
  static const cyan400 = Color(0xFF22D3EE);
  static const pink500 = Color(0xFFEC4899);
  static const pink400 = Color(0xFFF472B6);

  // 底部导航
  static const navBg = Color(0xE60F172A);

  // 错误
  static const error = Color(0xFFF44336);
  static const errorBg = Color(0x1AFF0000);
  static const errorBorder = Color(0x33FF0000);
}

ThemeData buildAppTheme() {
  return ThemeData(
    useMaterial3: true,
    brightness: Brightness.dark,
    scaffoldBackgroundColor: AppColors.bgDarkPrimary,
    colorScheme: const ColorScheme.dark(
      primary: AppColors.cyan500,
      secondary: AppColors.pink500,
      surface: AppColors.bgDarkSecondary,
      error: AppColors.error,
    ),
    appBarTheme: const AppBarTheme(
      backgroundColor: Colors.transparent,
      elevation: 0,
      centerTitle: true,
      titleTextStyle: TextStyle(
        color: Colors.white,
        fontSize: 17,
        fontWeight: FontWeight.w600,
      ),
      iconTheme: IconThemeData(color: Colors.white),
    ),
    textTheme: const TextTheme(
      bodyMedium: TextStyle(color: AppColors.textPrimary),
    ),
  );
}

/// 全局渐变背景（对应 bg_gradient 深色主题）
class AppGradientBackground extends StatelessWidget {
  final Widget child;

  const AppGradientBackground({super.key, required this.child});

  @override
  Widget build(BuildContext context) {
    return Container(
      decoration: const BoxDecoration(
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [AppColors.bgGradientStart, AppColors.bgGradientEnd],
        ),
      ),
      child: child,
    );
  }
}

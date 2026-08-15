import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'package:douyin_kit_flutter/theme/app_theme.dart';
import 'package:douyin_kit_flutter/ui/home_shell.dart';

void main() {
  runApp(const ProviderScope(child: DouYinKitApp()));
}

class DouYinKitApp extends StatelessWidget {
  const DouYinKitApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: '抖音工具箱',
      debugShowCheckedModeBanner: false,
      theme: buildAppTheme(),
      home: const HomeShell(),
    );
  }
}

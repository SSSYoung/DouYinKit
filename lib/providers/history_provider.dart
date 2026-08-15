import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'package:douyin_kit_flutter/data/history_database.dart';
import 'package:douyin_kit_flutter/providers/app_providers.dart';

/// 历史记录列表（AsyncNotifier，支持刷新）
class HistoryListNotifier extends AsyncNotifier<List<DownloadHistory>> {
  @override
  Future<List<DownloadHistory>> build() async {
    final db = ref.read(historyDbProvider);
    return db.queryAll();
  }

  Future<void> refresh() async {
    state = const AsyncLoading();
    state = await AsyncValue.guard(build);
  }

  Future<void> remove(DownloadHistory item) async {
    if (item.id == null) return;
    final db = ref.read(historyDbProvider);
    await db.delete(item.id!);
    await refresh();
  }

  Future<void> clearAll() async {
    final db = ref.read(historyDbProvider);
    await db.clear();
    await refresh();
  }
}

final historyListProvider =
    AsyncNotifierProvider<HistoryListNotifier, List<DownloadHistory>>(
        HistoryListNotifier.new);

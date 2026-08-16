import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'package:douyin_kit_flutter/data/history_database.dart';
import 'package:douyin_kit_flutter/services/audio_extract_service.dart';
import 'package:douyin_kit_flutter/services/download_service.dart';
import 'package:douyin_kit_flutter/services/instagram_parser.dart';
import 'package:douyin_kit_flutter/services/video_parser.dart';

/// 全局服务提供者
final videoParserProvider = Provider<VideoParser>((ref) => VideoParser());

final instagramParserProvider =
    Provider<InstagramParser>((ref) => InstagramParser());

final downloadServiceProvider =
    Provider<DownloadService>((ref) => DownloadService());

final audioExtractServiceProvider =
    Provider<AudioExtractService>((ref) => AudioExtractService());

final historyDbProvider =
    Provider<HistoryDatabase>((ref) => HistoryDatabase.instance);

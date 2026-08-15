import 'package:sqflite/sqflite.dart';
import 'package:path/path.dart' as p;

/// 下载历史实体（对应 Android 版 DownloadHistory）
class DownloadHistory {
  final int? id;
  final String videoId;
  final String title;
  final String author;
  final String coverUrl;
  final String filePath;
  final int fileSize;
  final String contentType; // "VIDEO" 或 "AUDIO"
  final int downloadTime;

  const DownloadHistory({
    this.id,
    required this.videoId,
    required this.title,
    required this.author,
    required this.coverUrl,
    required this.filePath,
    this.fileSize = 0,
    this.contentType = 'VIDEO',
    int? downloadTime,
  }) : downloadTime = downloadTime ?? 0;

  bool get isAudio => contentType == 'AUDIO';

  Map<String, Object?> toMap() => {
        if (id != null) 'id': id,
        'videoId': videoId,
        'title': title,
        'author': author,
        'coverUrl': coverUrl,
        'filePath': filePath,
        'fileSize': fileSize,
        'contentType': contentType,
        'downloadTime':
            downloadTime == 0 ? DateTime.now().millisecondsSinceEpoch : downloadTime,
      };

  factory DownloadHistory.fromMap(Map<String, Object?> map) => DownloadHistory(
        id: map['id'] as int?,
        videoId: map['videoId'] as String,
        title: map['title'] as String,
        author: map['author'] as String,
        coverUrl: map['coverUrl'] as String,
        filePath: map['filePath'] as String,
        fileSize: map['fileSize'] as int? ?? 0,
        contentType: map['contentType'] as String? ?? 'VIDEO',
        downloadTime: map['downloadTime'] as int? ?? 0,
      );
}

/// 历史记录数据库（对应 Android 版 AppDatabase + DownloadHistoryDao）
class HistoryDatabase {
  HistoryDatabase._();

  static final HistoryDatabase instance = HistoryDatabase._();
  static Database? _db;

  Future<Database> get database async {
    return _db ??= await _open();
  }

  Future<Database> _open() async {
    final dbPath = await getDatabasesPath();
    return openDatabase(
      p.join(dbPath, 'douyin_download_database.db'),
      version: 1,
      onCreate: (db, version) {
        return db.execute('''
          CREATE TABLE download_history(
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            videoId TEXT NOT NULL,
            title TEXT NOT NULL,
            author TEXT NOT NULL DEFAULT '',
            coverUrl TEXT NOT NULL DEFAULT '',
            filePath TEXT NOT NULL,
            fileSize INTEGER NOT NULL DEFAULT 0,
            contentType TEXT NOT NULL DEFAULT 'VIDEO',
            downloadTime INTEGER NOT NULL
          )
        ''');
      },
    );
  }

  Future<int> insert(DownloadHistory item) async {
    final db = await database;
    return db.insert('download_history', item.toMap());
  }

  Future<List<DownloadHistory>> queryAll() async {
    final db = await database;
    final rows = await db.query(
      'download_history',
      orderBy: 'downloadTime DESC',
    );
    return rows.map(DownloadHistory.fromMap).toList();
  }

  Future<int> delete(int id) async {
    final db = await database;
    return db.delete('download_history', where: 'id = ?', whereArgs: [id]);
  }

  Future<int> clear() async {
    final db = await database;
    return db.delete('download_history');
  }
}

/// 视频信息数据类
class VideoInfo {
  final String videoId;
  final String title;
  final String downloadUrl;
  final String coverUrl;
  final String author;
  final String description;

  const VideoInfo({
    required this.videoId,
    required this.title,
    required this.downloadUrl,
    this.coverUrl = '',
    this.author = '',
    this.description = '',
  });

  @override
  String toString() =>
      'VideoInfo(videoId: $videoId, title: $title, author: $author)';
}

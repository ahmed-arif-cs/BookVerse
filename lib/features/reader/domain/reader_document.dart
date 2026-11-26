import '../../catalogue/domain/book.dart';
import 'comic_document.dart';

class ReaderChapter {
  const ReaderChapter({required this.title, required this.text});

  final String title;
  final String text;
}

class ReaderDocument {
  const ReaderDocument({
    required this.book,
    required this.filePath,
    required this.location,
    required this.percentage,
    this.chapters = const <ReaderChapter>[],
    this.comicDocument,
  });

  final Book book;
  final String filePath;
  final String location;
  final double percentage;
  final List<ReaderChapter> chapters;
  final ComicDocument? comicDocument;

  bool get isEpub => book.format == BookFormat.epub;
  bool get isComic => book.format == BookFormat.cbz;
}

class ReaderBookmark {
  const ReaderBookmark({
    required this.bookId,
    required this.bookTitle,
    required this.location,
    required this.createdAt,
  });

  final String bookId;
  final String bookTitle;
  final String location;
  final DateTime createdAt;
}

class ReaderPosition {
  const ReaderPosition._();

  static String epub(int chapter, double offset) =>
      'epub:$chapter:${offset.toStringAsFixed(2)}';

  static String pdf(int page) => 'pdf:$page';

  static String comic(int pageIndex) => 'comic:${pageIndex.clamp(0, 1 << 31)}';

  static int comicPage(String? location) {
    if (location == null || !location.startsWith('comic:')) return 0;
    return int.tryParse(location.substring(6))?.clamp(0, 1 << 31) ?? 0;
  }

  static int epubChapter(String? location) {
    if (location == null || !location.startsWith('epub:')) return 0;
    final List<String> parts = location.split(':');
    if (parts.length == 2) return 0;
    return int.tryParse(parts[1])?.clamp(0, 1 << 31) ?? 0;
  }

  static double epubOffset(String? location) {
    if (location == null || !location.startsWith('epub:')) return 0;
    final List<String> parts = location.split(':');
    final String value = parts.length == 2 ? parts[1] : parts.last;
    return double.tryParse(value)?.clamp(0, double.infinity).toDouble() ?? 0;
  }

  static int pdfPage(String? location) {
    if (location == null || !location.startsWith('pdf:')) return 1;
    return int.tryParse(location.substring(4))?.clamp(1, 1 << 31) ?? 1;
  }
}

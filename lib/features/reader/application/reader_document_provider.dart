import 'dart:io';

import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../catalogue/application/catalogue_providers.dart';
import '../../catalogue/domain/book.dart';
import '../../library/application/library_providers.dart';
import '../../library/data/download_manager.dart';
import '../../library/data/library_repository.dart';
import '../data/comic_document_loader.dart';
import '../data/reader_document_loader.dart';
import '../domain/comic_document.dart';
import '../domain/reader_document.dart';

final readerDocumentProvider = FutureProvider.family<ReaderDocument, String>((
  Ref ref,
  String bookId,
) async {
  final LibraryRepository repository = await ref.read(
    libraryRepositoryProvider.future,
  );
  final Book? book =
      await repository.getBook(bookId) ??
      await ref.read(catalogueBookProvider(bookId).future);
  if (book == null) {
    throw const ReaderLoadException('This book is not available offline.');
  }
  final download = await repository.getDownload(book.id);
  if (download?.status != DownloadStatus.completed.name ||
      download?.path == null) {
    throw const ReaderLoadException(
      'Download this book before opening it in the offline reader.',
    );
  }
  final String filePath = download!.path!;
  final FileSystemEntityType sourceType = await FileSystemEntity.type(
    filePath,
    followLinks: false,
  );
  final ComicDocument? comicDocument;
  final List<ReaderChapter> chapters;
  if (book.format == BookFormat.cbz) {
    if (sourceType != FileSystemEntityType.file &&
        sourceType != FileSystemEntityType.directory) {
      throw const ReaderLoadException(
        'The downloaded comic file or image folder is missing or unsafe.',
      );
    }
    comicDocument = await const ComicDocumentLoader().load(filePath, book);
    chapters = const <ReaderChapter>[];
  } else {
    if (sourceType != FileSystemEntityType.file) {
      throw const ReaderLoadException(
        'The downloaded book file is missing. Download it again from Book Details.',
      );
    }
    final File file = File(filePath);
    const ReaderDocumentLoader loader = ReaderDocumentLoader();
    if (book.format == BookFormat.epub) {
      chapters = await loader.loadEpub(file, book);
    } else {
      await loader.validatePdf(file, book);
      chapters = const <ReaderChapter>[];
    }
    comicDocument = null;
  }

  await repository.cacheBook(book);
  await repository.recordHistory(book.id);
  final ({String location, double percentage})? progress = await repository
      .getProgress(book.id);
  final String location =
      progress?.location ??
      switch (book.format) {
        BookFormat.cbz => ReaderPosition.comic(0),
        BookFormat.pdf => ReaderPosition.pdf(1),
        BookFormat.epub => ReaderPosition.epub(0, 0),
      };
  ref.invalidate(readingHistoryProvider);
  ref.invalidate(continueReadingProvider);

  return ReaderDocument(
    book: book,
    filePath: filePath,
    location: location,
    percentage: progress?.percentage ?? 0,
    chapters: chapters,
    comicDocument: comicDocument,
  );
});

class ReaderLoadException implements Exception {
  const ReaderLoadException(this.message);

  final String message;

  @override
  String toString() => message;
}

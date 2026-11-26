import 'dart:io';

import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../catalogue/application/catalogue_providers.dart';
import '../../catalogue/domain/book.dart';
import '../../library/application/library_providers.dart';
import '../../library/data/download_manager.dart';
import '../../library/data/library_repository.dart';
import '../data/reader_document_loader.dart';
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
  if (book.format == BookFormat.cbz) {
    throw const ReaderLoadException('Comic books are not supported here.');
  }
  final download = await repository.getDownload(book.id);
  if (download?.status != DownloadStatus.completed.name ||
      download?.path == null) {
    throw const ReaderLoadException(
      'Download this book before opening it in the offline reader.',
    );
  }
  final File file = File(download!.path!);
  if (!await file.exists()) {
    throw const ReaderLoadException(
      'The downloaded book file is missing. Download it again from Book Details.',
    );
  }

  const ReaderDocumentLoader loader = ReaderDocumentLoader();
  final List<ReaderChapter> chapters;
  if (book.format == BookFormat.epub) {
    chapters = await loader.loadEpub(file, book);
  } else {
    await loader.validatePdf(file, book);
    chapters = const <ReaderChapter>[];
  }

  await repository.cacheBook(book);
  await repository.recordHistory(book.id);
  final ({String location, double percentage})? progress = await repository
      .getProgress(book.id);
  final String location =
      progress?.location ??
      (book.format == BookFormat.pdf
          ? ReaderPosition.pdf(1)
          : ReaderPosition.epub(0, 0));
  ref.invalidate(readingHistoryProvider);
  ref.invalidate(continueReadingProvider);

  return ReaderDocument(
    book: book,
    filePath: file.path,
    location: location,
    percentage: progress?.percentage ?? 0,
    chapters: chapters,
  );
});

class ReaderLoadException implements Exception {
  const ReaderLoadException(this.message);

  final String message;

  @override
  String toString() => message;
}

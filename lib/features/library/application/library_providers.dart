import 'dart:async';
import 'dart:io';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:path_provider/path_provider.dart';

import '../../catalogue/domain/book.dart';
import '../../reader/domain/reader_document.dart';
import '../data/app_database.dart';
import '../data/download_manager.dart';
import '../data/library_repository.dart';

final FutureProvider<AppDatabase> localDatabaseProvider =
    FutureProvider<AppDatabase>((Ref ref) async {
      final Directory directory = await getApplicationSupportDirectory();
      final Directory databaseDirectory = Directory(
        '${directory.path}/database',
      );
      await databaseDirectory.create(recursive: true);
      final AppDatabase database = AppDatabase.forFile(
        File('${databaseDirectory.path}/bookverse.sqlite'),
      );
      ref.onDispose(() => unawaited(database.close()));
      return database;
    });

final FutureProvider<LibraryRepository> libraryRepositoryProvider =
    FutureProvider<LibraryRepository>(
      (Ref ref) async =>
          LibraryRepository(await ref.watch(localDatabaseProvider.future)),
    );

final FutureProvider<DownloadManager> downloadManagerProvider =
    FutureProvider<DownloadManager>((Ref ref) async {
      final Directory directory = await getApplicationSupportDirectory();
      final Directory downloads = Directory('${directory.path}/downloads');
      await downloads.create(recursive: true);
      return DownloadManager(
        repository: await ref.watch(libraryRepositoryProvider.future),
        storageDirectory: downloads,
      );
    });

final FutureProvider<List<Book>> downloadedBooksProvider =
    FutureProvider<List<Book>>((Ref ref) async {
      return (await ref.watch(libraryRepositoryProvider.future))
          .getDownloadedBooks();
    });

final FutureProvider<List<Book>> bookmarkedBooksProvider =
    FutureProvider<List<Book>>((Ref ref) async {
      return (await ref.watch(libraryRepositoryProvider.future))
          .getBookmarkedBooks();
    });

final FutureProvider<List<ReaderBookmark>> readerBookmarksProvider =
    FutureProvider<List<ReaderBookmark>>((Ref ref) async {
      return (await ref.watch(libraryRepositoryProvider.future))
          .getReaderBookmarks();
    });

final FutureProvider<List<Book>> readingHistoryProvider =
    FutureProvider<List<Book>>((Ref ref) async {
      return (await ref.watch(libraryRepositoryProvider.future))
          .getHistoryBooks();
    });

final FutureProvider<List<ReadingList>> readingListsProvider =
    FutureProvider<List<ReadingList>>((Ref ref) async {
      return (await ref.watch(libraryRepositoryProvider.future))
          .getReadingLists();
    });

final FutureProvider<int> downloadedSizeProvider = FutureProvider<int>(
  (Ref ref) async =>
      (await ref.watch(downloadManagerProvider.future)).getDownloadedSize(),
);

final bookmarkedProvider = FutureProvider.family<bool, String>(
  (Ref ref, String bookId) async =>
      (await ref.watch(libraryRepositoryProvider.future)).isBookmarked(bookId),
);

final downloadRecordProvider = FutureProvider.family<Download?, String>(
  (Ref ref, String bookId) async =>
      (await ref.watch(libraryRepositoryProvider.future)).getDownload(bookId),
);

final readingListBooksProvider = FutureProvider.family<List<Book>, int>(
  (Ref ref, int listId) async =>
      (await ref.watch(libraryRepositoryProvider.future)).getListBooks(listId),
);

final FutureProvider<Book?> continueReadingProvider = FutureProvider<Book?>(
  (Ref ref) async =>
      (await ref.watch(libraryRepositoryProvider.future)).getContinueReading(),
);

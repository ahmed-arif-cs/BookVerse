import 'dart:convert';

import 'package:drift/drift.dart';

import '../../catalogue/domain/book.dart';
import '../../reader/domain/reader_document.dart';
import 'app_database.dart';

class LibraryRepository {
  LibraryRepository(this.database);

  final AppDatabase database;

  Future<void> cacheBook(Book book) async {
    await database
        .into(database.books)
        .insertOnConflictUpdate(
          BooksCompanion.insert(
            id: book.id,
            title: book.title,
            authors: book.authorLabel,
            language: book.language.name,
            category: book.category,
            metadata: jsonEncode(book.toJson()),
          ),
        );
    await database.customStatement(
      'DELETE FROM books_fts WHERE book_id = ?',
      <Object?>[book.id],
    );
    await database.customStatement(
      'INSERT INTO books_fts (book_id, title, authors) VALUES (?, ?, ?)',
      <Object?>[book.id, book.title, book.authorLabel],
    );
  }

  Future<Book?> getBook(String bookId) async {
    final CachedBookRow? row = await (database.select(
      database.books,
    )..where((Books table) => table.id.equals(bookId))).getSingleOrNull();
    return row == null ? null : Book.fromJson(_decodeMetadata(row.metadata));
  }

  Future<List<Book>> searchBooks(String query) async {
    final String trimmed = query.trim();
    final List<QueryRow> rows;
    if (trimmed.isEmpty) {
      rows = await database
          .customSelect(
            'SELECT metadata FROM books ORDER BY title COLLATE NOCASE',
          )
          .get();
    } else {
      final String match = trimmed
          .split(RegExp(r'\s+'))
          .map((String part) => '"${part.replaceAll('"', '""')}"')
          .join(' AND ');
      rows = await database
          .customSelect(
            'SELECT books.metadata FROM books '
            'JOIN books_fts ON books.id = books_fts.book_id '
            'WHERE books_fts MATCH ? ORDER BY books.title COLLATE NOCASE',
            variables: <Variable<Object>>[Variable<String>(match)],
          )
          .get();
    }
    return rows
        .map(
          (QueryRow row) =>
              Book.fromJson(_decodeMetadata(row.read<String>('metadata'))),
        )
        .toList(growable: false);
  }

  Future<bool> isBookmarked(String bookId) async {
    final List<QueryRow> rows = await database
        .customSelect(
          'SELECT id FROM bookmarks WHERE book_id = ? LIMIT 1',
          variables: <Variable<Object>>[Variable<String>(bookId)],
        )
        .get();
    return rows.isNotEmpty;
  }

  Future<void> toggleBookmark(String bookId) async {
    if (await isBookmarked(bookId)) {
      await database.customStatement(
        'DELETE FROM bookmarks WHERE book_id = ?',
        <Object?>[bookId],
      );
    } else {
      await database
          .into(database.bookmarks)
          .insert(
            BookmarksCompanion.insert(
              bookId: bookId,
              createdAt: DateTime.now(),
            ),
          );
    }
  }

  Future<void> toggleBookmarkAt(String bookId, String location) async {
    final List<QueryRow> rows = await database
        .customSelect(
          'SELECT id FROM bookmarks WHERE book_id = ? AND location = ? LIMIT 1',
          variables: <Variable<Object>>[
            Variable<String>(bookId),
            Variable<String>(location),
          ],
        )
        .get();
    if (rows.isNotEmpty) {
      await database.customStatement(
        'DELETE FROM bookmarks WHERE book_id = ? AND location = ?',
        <Object?>[bookId, location],
      );
      return;
    }
    await database
        .into(database.bookmarks)
        .insert(
          BookmarksCompanion.insert(
            bookId: bookId,
            location: Value<String>(location),
            createdAt: DateTime.now(),
          ),
        );
  }

  Future<List<ReaderBookmark>> getReaderBookmarks() async {
    final List<QueryRow> rows = await database
        .customSelect(
          'SELECT books.id AS book_id, books.title AS book_title, '
          'bookmarks.location AS location, bookmarks.created_at AS created_at '
          'FROM bookmarks JOIN books ON books.id = bookmarks.book_id '
          'ORDER BY bookmarks.created_at DESC',
        )
        .get();
    return rows
        .map(
          (QueryRow row) => ReaderBookmark(
            bookId: row.read<String>('book_id'),
            bookTitle: row.read<String>('book_title'),
            location: row.read<String>('location'),
            createdAt: row.read<DateTime>('created_at'),
          ),
        )
        .toList(growable: false);
  }

  Future<List<Book>> getBookmarkedBooks() => _booksFromQuery(
    'SELECT DISTINCT books.metadata FROM books '
    'JOIN bookmarks ON bookmarks.book_id = books.id '
    'ORDER BY books.title COLLATE NOCASE',
  );

  Future<void> recordHistory(String bookId) async {
    await database
        .into(database.readingHistory)
        .insert(
          ReadingHistoryCompanion.insert(
            bookId: bookId,
            openedAt: DateTime.now(),
          ),
        );
  }

  Future<List<Book>> getHistoryBooks() => _booksFromQuery(
    'SELECT books.metadata FROM books '
    'JOIN (SELECT book_id, MAX(opened_at) AS last_opened FROM reading_history '
    'GROUP BY book_id) history ON history.book_id = books.id '
    'ORDER BY history.last_opened DESC',
  );

  Future<void> saveProgress({
    required String bookId,
    required String location,
    required double percentage,
  }) async {
    await database
        .into(database.readingProgress)
        .insertOnConflictUpdate(
          ReadingProgressCompanion.insert(
            bookId: bookId,
            location: location,
            percentage: Value<double>(percentage.clamp(0, 1)),
            updatedAt: DateTime.now(),
          ),
        );
  }

  Future<({String location, double percentage})?> getProgress(
    String bookId,
  ) async {
    final QueryRow? row = await database
        .customSelect(
          'SELECT location, percentage FROM reading_progress '
          'WHERE book_id = ? LIMIT 1',
          variables: <Variable<Object>>[Variable<String>(bookId)],
        )
        .getSingleOrNull();
    if (row == null) return null;
    return (
      location: row.read<String>('location'),
      percentage: row.read<double>('percentage'),
    );
  }

  Future<Book?> getContinueReading() async {
    final List<QueryRow> rows = await database
        .customSelect(
          'SELECT books.metadata FROM books '
          'JOIN reading_progress ON reading_progress.book_id = books.id '
          'WHERE reading_progress.percentage < 1 '
          'ORDER BY reading_progress.updated_at DESC LIMIT 1',
        )
        .get();
    return rows.isEmpty
        ? null
        : Book.fromJson(_decodeMetadata(rows.first.read<String>('metadata')));
  }

  Future<void> saveDownload({
    required String bookId,
    required String status,
    String? path,
    int sizeBytes = 0,
    String? checksum,
    double progress = 0,
    String? error,
  }) async {
    await database
        .into(database.downloads)
        .insertOnConflictUpdate(
          DownloadsCompanion.insert(
            bookId: bookId,
            status: status,
            path: Value<String?>(path),
            sizeBytes: Value<int>(sizeBytes),
            checksum: Value<String?>(checksum),
            progress: Value<double>(progress.clamp(0, 1)),
            error: Value<String?>(error),
            updatedAt: DateTime.now(),
          ),
        );
  }

  Future<Download?> getDownload(String bookId) => (database.select(
    database.downloads,
  )..where((Downloads table) => table.bookId.equals(bookId))).getSingleOrNull();

  Future<List<Book>> getDownloadedBooks() => _booksFromQuery(
    "SELECT books.metadata FROM books JOIN downloads "
    "ON downloads.book_id = books.id WHERE downloads.status = 'completed' "
    'ORDER BY downloads.updated_at DESC',
  );

  Future<int> getDownloadedSize() async {
    final List<QueryRow> rows = await database
        .customSelect(
          "SELECT COALESCE(SUM(size_bytes), 0) AS total FROM downloads "
          "WHERE status = 'completed'",
        )
        .get();
    return rows.single.read<int>('total');
  }

  Future<void> clearDownloads() async {
    await database.delete(database.downloads).go();
  }

  Future<int> createReadingList(String name) async {
    final DateTime now = DateTime.now();
    return database
        .into(database.readingLists)
        .insert(
          ReadingListsCompanion.insert(
            name: name.trim(),
            createdAt: now,
            updatedAt: now,
          ),
        );
  }

  Future<void> renameReadingList(int id, String name) async {
    await (database.update(
      database.readingLists,
    )..where((ReadingLists table) => table.id.equals(id))).write(
      ReadingListsCompanion(
        name: Value<String>(name.trim()),
        updatedAt: Value<DateTime>(DateTime.now()),
      ),
    );
  }

  Future<void> deleteReadingList(int id) async {
    await (database.delete(
      database.listItems,
    )..where((ListItems table) => table.listId.equals(id))).go();
    await (database.delete(
      database.readingLists,
    )..where((ReadingLists table) => table.id.equals(id))).go();
  }

  Future<List<ReadingList>> getReadingLists() =>
      database.select(database.readingLists).get();

  Future<void> addBookToList(int listId, String bookId) async {
    final List<QueryRow> exists = await database
        .customSelect(
          'SELECT id FROM list_items WHERE list_id = ? AND book_id = ? LIMIT 1',
          variables: <Variable<Object>>[
            Variable<int>(listId),
            Variable<String>(bookId),
          ],
        )
        .get();
    if (exists.isEmpty) {
      await database
          .into(database.listItems)
          .insert(
            ListItemsCompanion.insert(
              listId: listId,
              bookId: bookId,
              addedAt: DateTime.now(),
            ),
          );
    }
  }

  Future<List<Book>> getListBooks(int listId) => _booksFromQuery(
    'SELECT books.metadata FROM books '
    'JOIN list_items ON list_items.book_id = books.id '
    'WHERE list_items.list_id = ? ORDER BY list_items.added_at DESC',
    variables: <Variable<Object>>[Variable<int>(listId)],
  );

  Future<List<Book>> _booksFromQuery(
    String sql, {
    List<Variable<Object>> variables = const <Variable<Object>>[],
  }) async {
    final List<QueryRow> rows = await database
        .customSelect(sql, variables: variables)
        .get();
    return rows
        .map(
          (QueryRow row) =>
              Book.fromJson(_decodeMetadata(row.read<String>('metadata'))),
        )
        .toList(growable: false);
  }
}

Map<String, Object?> _decodeMetadata(String json) =>
    (jsonDecode(json) as Map<Object?, Object?>).cast<String, Object?>();

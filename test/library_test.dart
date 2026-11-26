import 'dart:convert';
import 'dart:io';
import 'dart:typed_data';

import 'package:bookverse/features/catalogue/domain/book.dart';
import 'package:bookverse/features/library/data/app_database.dart';
import 'package:bookverse/features/library/data/book_file_validator.dart';
import 'package:bookverse/features/library/data/download_manager.dart';
import 'package:bookverse/features/library/data/library_repository.dart';
import 'package:crypto/crypto.dart';
import 'package:dio/dio.dart';
import 'package:drift/drift.dart' show QueryRow;
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('Drift schema and repository', () {
    test('opens schema v1 with all tables and the FTS virtual table', () async {
      final AppDatabase database = AppDatabase();
      addTearDown(database.close);

      final int version =
          (await database.customSelect('PRAGMA user_version').getSingle())
              .read<int>('user_version');
      final List<QueryRow> tables = await database
          .customSelect(
            "SELECT name FROM sqlite_master WHERE type IN ('table', 'view')",
          )
          .get();
      final Set<String> names = tables
          .map((QueryRow row) => row.read<String>('name'))
          .toSet();

      expect(version, 1);
      expect(
        names,
        containsAll(<String>[
          'books',
          'downloads',
          'bookmarks',
          'reading_progress',
          'reading_history',
          'reading_lists',
          'list_items',
          'achievements',
          'books_fts',
        ]),
      );
    });

    test(
      'FTS search and library repository operations persist locally',
      () async {
        final AppDatabase database = AppDatabase();
        addTearDown(database.close);
        final LibraryRepository repository = LibraryRepository(database);
        final Book book = _book(
          id: 'river-book',
          title: 'River Stories',
          authors: <String>['A. Writer'],
        );
        await repository.cacheBook(book);

        expect((await repository.searchBooks('River')).single.id, book.id);
        await repository.toggleBookmarkAt(book.id, 'epub:2:54.00');
        expect(await repository.isBookmarked(book.id), isTrue);
        expect((await repository.getBookmarkedBooks()).single.id, book.id);
        expect(
          (await repository.getReaderBookmarks()).single.location,
          'epub:2:54.00',
        );
        await repository.toggleBookmarkAt(book.id, 'epub:2:54.00');
        expect(await repository.getReaderBookmarks(), isEmpty);
        await repository.toggleBookmarkAt(book.id, 'epub:2:54.00');
        await repository.recordHistory(book.id);
        expect((await repository.getHistoryBooks()).single.id, book.id);
        await repository.saveProgress(
          bookId: book.id,
          location: 'chapter-1',
          percentage: 0.25,
        );
        expect((await repository.getContinueReading())?.id, book.id);
        final ({String location, double percentage})? restoredProgress =
            await repository.getProgress(book.id);
        expect(restoredProgress?.location, 'chapter-1');
        expect(restoredProgress?.percentage, 0.25);

        final int listId = await repository.createReadingList('Favorites');
        await repository.addBookToList(listId, book.id);
        expect((await repository.getListBooks(listId)).single.id, book.id);
        await repository.renameReadingList(listId, 'Classics');
        expect((await repository.getReadingLists()).single.name, 'Classics');
        await repository.deleteReadingList(listId);
        expect(await repository.getReadingLists(), isEmpty);

        await repository.saveDownload(
          bookId: book.id,
          status: DownloadStatus.completed.name,
          sizeBytes: 2048,
          checksum: book.checksum,
        );
        expect(await repository.getDownloadedSize(), 2048);
        await repository.clearDownloads();
        expect(await repository.getDownloadedBooks(), isEmpty);
      },
    );
  });

  group('book file validation', () {
    const BookFileValidator validator = BookFileValidator();

    test('accepts PDF header and matching SHA-256', () {
      final Uint8List bytes = Uint8List.fromList(<int>[
        ...ascii.encode('%PDF-1.7'),
        0x0a,
      ]);
      expect(
        () => validator.validateBytes(bytes, _bookForBytes(bytes)),
        returnsNormally,
      );
    });

    test('accepts EPUB ZIP with first uncompressed mimetype entry', () {
      final Uint8List bytes = _zip(<_ZipEntryData>[
        _ZipEntryData('mimetype', ascii.encode('application/epub+zip')),
        _ZipEntryData('OPS/chapter.xhtml', ascii.encode('<html/>')),
      ]);
      expect(
        () => validator.validateBytes(
          bytes,
          _bookForBytes(bytes, format: BookFormat.epub),
        ),
        returnsNormally,
      );
    });

    test('accepts CBZ ZIP containing an image entry', () {
      final Uint8List bytes = _zip(<_ZipEntryData>[
        const _ZipEntryData('pages/001.jpg', <int>[0xff, 0xd8, 0xff]),
      ]);
      expect(
        () => validator.validateBytes(
          bytes,
          _bookForBytes(bytes, format: BookFormat.cbz),
        ),
        returnsNormally,
      );
    });

    test('rejects a wrong file type even with a matching checksum', () {
      final Uint8List bytes = Uint8List.fromList(ascii.encode('not a PDF'));
      expect(
        () => validator.validateBytes(bytes, _bookForBytes(bytes)),
        throwsA(isA<FileValidationException>()),
      );
    });

    test('rejects a catalogue size larger than the configured maximum', () {
      final Uint8List bytes = Uint8List.fromList(ascii.encode('%PDF-1.7'));
      final Book book = _bookForBytes(
        bytes,
        fileSizeBytes: maximumBookFileBytes + 1,
      );
      expect(
        () => validator.validateBytes(bytes, book),
        throwsA(isA<FileValidationException>()),
      );
    });

    test('rejects a bad SHA-256 checksum', () {
      final Uint8List bytes = Uint8List.fromList(ascii.encode('%PDF-1.7'));
      final Book book = _bookForBytes(
        bytes,
        checksum: List<String>.filled(64, '0').join(),
      );
      expect(
        () => validator.validateBytes(bytes, book),
        throwsA(isA<FileValidationException>()),
      );
    });

    test('rejects a ZIP bomb based on declared expanded size', () {
      final Uint8List bytes = _zip(<_ZipEntryData>[
        const _ZipEntryData('page.jpg', <int>[
          0x00,
        ], declaredSize: maximumArchiveUncompressedBytes + 1),
      ]);
      expect(
        () => validator.validateBytes(
          bytes,
          _bookForBytes(bytes, format: BookFormat.cbz),
        ),
        throwsA(isA<FileValidationException>()),
      );
    });

    test('rejects archive path traversal', () {
      final Uint8List bytes = _zip(<_ZipEntryData>[
        const _ZipEntryData('../outside.jpg', <int>[0xff, 0xd8, 0xff]),
      ]);
      expect(
        () => validator.validateBytes(
          bytes,
          _bookForBytes(bytes, format: BookFormat.cbz),
        ),
        throwsA(isA<FileValidationException>()),
      );
    });
  });

  group('download manager', () {
    test('download state machine permits safe lifecycle changes only', () {
      expect(
        DownloadStateMachine.canTransition(
          DownloadStatus.queued,
          DownloadStatus.downloading,
        ),
        isTrue,
      );
      expect(
        DownloadStateMachine.canTransition(
          DownloadStatus.downloading,
          DownloadStatus.paused,
        ),
        isTrue,
      );
      expect(
        DownloadStateMachine.canTransition(
          DownloadStatus.completed,
          DownloadStatus.downloading,
        ),
        isFalse,
      );
      expect(
        DownloadStateMachine.canTransition(
          DownloadStatus.cancelled,
          DownloadStatus.completed,
        ),
        isFalse,
      );
    });

    test(
      'uses an injected fake HTTPS adapter and validates before completion',
      () async {
        final Directory directory = await Directory.systemTemp.createTemp(
          'bookverse-download-',
        );
        addTearDown(() => directory.delete(recursive: true));
        final AppDatabase database = AppDatabase();
        addTearDown(database.close);
        final LibraryRepository repository = LibraryRepository(database);
        final Uint8List bytes = Uint8List.fromList(
          ascii.encode('%PDF-1.7\nlocal test'),
        );
        final Book book = _bookForBytes(bytes, fileSizeBytes: bytes.length);
        final Dio dio = Dio()..httpClientAdapter = _StaticAdapter(bytes);
        addTearDown(dio.close);
        final DownloadManager manager = DownloadManager(
          repository: repository,
          storageDirectory: directory,
          dio: dio,
        );

        await manager.download(book);

        final Download? record = await repository.getDownload(book.id);
        expect(record?.status, DownloadStatus.completed.name);
        expect(await File(record!.path!).exists(), isTrue);
        expect(record.checksum, sha256.convert(bytes).toString());
        expect(await manager.getDownloadedSize(), bytes.length);
      },
    );

    test('rejects non-HTTPS mock sources without issuing a request', () async {
      final Directory directory = await Directory.systemTemp.createTemp(
        'bookverse-download-',
      );
      addTearDown(() => directory.delete(recursive: true));
      final AppDatabase database = AppDatabase();
      addTearDown(database.close);
      final LibraryRepository repository = LibraryRepository(database);
      final _StaticAdapter adapter = _StaticAdapter(Uint8List(0));
      final Dio dio = Dio()..httpClientAdapter = adapter;
      addTearDown(dio.close);
      final DownloadManager manager = DownloadManager(
        repository: repository,
        storageDirectory: directory,
        dio: dio,
      );

      await manager.download(
        _book(url: 'mock://catalogue/mock-book', checksum: 'MOCK-checksum'),
      );

      expect(adapter.requestCount, 0);
      expect(
        (await repository.getDownload('test-book'))?.status,
        DownloadStatus.failed.name,
      );
    });
  });
}

Book _book({
  String id = 'test-book',
  String title = 'Test Book',
  List<String> authors = const <String>['Test Author'],
  String url = 'https://unit.test/book.pdf',
  String checksum =
      'aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa',
  int fileSizeBytes = 0,
}) => Book(
  id: id,
  title: title,
  authors: authors,
  language: BookLanguage.en,
  category: 'Test',
  description: 'A local fixture for tests.',
  coverUrl: null,
  format: BookFormat.pdf,
  fileUrl: url,
  fileSizeBytes: fileSizeBytes,
  checksum: checksum,
  source: 'MOCK test source',
  license: 'MOCK test license',
  attribution: 'MOCK test attribution',
  permissionStatus: 'MOCK test permission',
  addedAt: DateTime.utc(2026),
  downloadCount: null,
);

Book _bookForBytes(
  Uint8List bytes, {
  BookFormat format = BookFormat.pdf,
  String? checksum,
  int fileSizeBytes = 0,
}) => Book(
  id: 'test-book',
  title: 'Test Book',
  authors: const <String>['Test Author'],
  language: BookLanguage.en,
  category: 'Test',
  description: 'A local fixture for tests.',
  coverUrl: null,
  format: format,
  fileUrl: 'https://unit.test/book.${format.name}',
  fileSizeBytes: fileSizeBytes,
  checksum: checksum ?? sha256.convert(bytes).toString(),
  source: 'MOCK test source',
  license: 'MOCK test license',
  attribution: 'MOCK test attribution',
  permissionStatus: 'MOCK test permission',
  addedAt: DateTime.utc(2026),
  downloadCount: null,
);

class _ZipEntryData {
  const _ZipEntryData(this.name, this.bytes, {this.declaredSize});

  final String name;
  final List<int> bytes;
  final int? declaredSize;
}

Uint8List _zip(List<_ZipEntryData> entries) {
  final BytesBuilder localFiles = BytesBuilder(copy: false);
  final List<Uint8List> centralEntries = <Uint8List>[];
  int localOffset = 0;
  for (final _ZipEntryData entry in entries) {
    final List<int> name = utf8.encode(entry.name);
    final int declaredSize = entry.declaredSize ?? entry.bytes.length;
    final Uint8List local = Uint8List(30);
    final ByteData localData = ByteData.sublistView(local);
    localData.setUint32(0, 0x04034b50, Endian.little);
    localData.setUint16(4, 20, Endian.little);
    localData.setUint32(18, entry.bytes.length, Endian.little);
    localData.setUint32(22, declaredSize, Endian.little);
    localData.setUint16(26, name.length, Endian.little);
    localFiles.add(local);
    localFiles.add(name);
    localFiles.add(entry.bytes);

    final Uint8List central = Uint8List(46);
    final ByteData centralData = ByteData.sublistView(central);
    centralData.setUint32(0, 0x02014b50, Endian.little);
    centralData.setUint16(4, 20, Endian.little);
    centralData.setUint16(6, 20, Endian.little);
    centralData.setUint32(20, entry.bytes.length, Endian.little);
    centralData.setUint32(24, declaredSize, Endian.little);
    centralData.setUint16(28, name.length, Endian.little);
    centralData.setUint32(42, localOffset, Endian.little);
    centralEntries.add(Uint8List.fromList(<int>[...central, ...name]));
    localOffset += local.length + name.length + entry.bytes.length;
  }
  final Uint8List centralDirectory = Uint8List.fromList(
    centralEntries.expand((Uint8List entry) => entry).toList(),
  );
  final Uint8List end = Uint8List(22);
  final ByteData endData = ByteData.sublistView(end);
  endData.setUint32(0, 0x06054b50, Endian.little);
  endData.setUint16(8, entries.length, Endian.little);
  endData.setUint16(10, entries.length, Endian.little);
  endData.setUint32(12, centralDirectory.length, Endian.little);
  endData.setUint32(16, localOffset, Endian.little);
  return Uint8List.fromList(<int>[
    ...localFiles.takeBytes(),
    ...centralDirectory,
    ...end,
  ]);
}

class _StaticAdapter implements HttpClientAdapter {
  _StaticAdapter(this.bytes);

  final Uint8List bytes;
  int requestCount = 0;

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) async {
    requestCount++;
    return ResponseBody.fromBytes(
      bytes,
      200,
      headers: <String, List<String>>{
        Headers.contentTypeHeader: <String>['application/pdf'],
        Headers.contentLengthHeader: <String>[bytes.length.toString()],
      },
    );
  }

  @override
  void close({bool force = false}) {}
}

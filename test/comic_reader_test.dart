import 'dart:convert';
import 'dart:io';
import 'dart:typed_data';

import 'package:bookverse/features/catalogue/domain/book.dart';
import 'package:bookverse/features/library/data/app_database.dart';
import 'package:bookverse/features/library/data/book_file_validator.dart';
import 'package:bookverse/features/library/data/library_repository.dart';
import 'package:bookverse/features/reader/data/comic_document_loader.dart';
import 'package:bookverse/features/reader/domain/comic_document.dart';
import 'package:bookverse/features/reader/domain/reader_document.dart';
import 'package:crypto/crypto.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('comic page ordering and position', () {
    test('natural ordering places numbered pages in numeric order', () {
      final List<String> names = <String>[
        'chapter/page10.webp',
        'chapter/page2.webp',
        'chapter/page1.webp',
      ]..sort(compareNaturalComicPageNames);

      expect(names, <String>[
        'chapter/page1.webp',
        'chapter/page2.webp',
        'chapter/page10.webp',
      ]);
    });

    test('direction toggles page order and comic positions restore', () {
      expect(ComicReadingDirection.leftToRight.reversesPages, isFalse);
      expect(
        ComicReadingDirection.leftToRight.toggled(),
        ComicReadingDirection.rightToLeft,
      );
      expect(ComicReadingDirection.rightToLeft.reversesPages, isTrue);
      expect(ReaderPosition.comic(47), 'comic:47');
      expect(ReaderPosition.comicPage('comic:47'), 47);
      expect(ReaderPosition.comicPage('comic:invalid'), 0);
    });
  });

  group('comic reading persistence', () {
    test(
      'restores the saved page and bookmark from the local library',
      () async {
        final AppDatabase database = AppDatabase();
        addTearDown(database.close);
        final LibraryRepository repository = LibraryRepository(database);
        final Book book = _comicBook(Uint8List(0));
        await repository.cacheBook(book);
        await repository.saveProgress(
          bookId: book.id,
          location: ReaderPosition.comic(47),
          percentage: 0.47,
        );
        await repository.toggleBookmarkAt(book.id, ReaderPosition.comic(47));

        final ({String location, double percentage})? restored =
            await repository.getProgress(book.id);
        expect(restored?.location, 'comic:47');
        expect(restored?.percentage, 0.47);
        expect(
          (await repository.getReaderBookmarks()).single.location,
          'comic:47',
        );
      },
    );
  });

  group('comic page window cache', () {
    test('keeps a small least-recently-used window', () async {
      final List<int> loaded = <int>[];
      final ComicPageWindowCache cache = ComicPageWindowCache(
        capacity: 3,
        loader: (int index) async {
          loaded.add(index);
          return Uint8List.fromList(<int>[index]);
        },
      );

      await cache.load(0);
      await cache.load(1);
      await cache.load(2);
      await cache.load(0);
      await cache.load(3);
      expect(cache.cachedPageCount, 3);
      await cache.load(1);
      expect(loaded, <int>[0, 1, 2, 3, 1]);
    });

    test('warms the current page and one neighbor on either side', () async {
      final List<int> loaded = <int>[];
      final ComicPageWindowCache cache = ComicPageWindowCache(
        loader: (int index) async {
          loaded.add(index);
          return Uint8List.fromList(<int>[index]);
        },
      );

      await cache.warmAround(3, 9);
      expect(loaded, <int>[2, 3, 4]);
      expect(cache.cachedPageCount, 3);
    });
  });

  group('safe comic loading', () {
    const ComicDocumentLoader loader = ComicDocumentLoader();

    test(
      'indexes a generated multi-megabyte CBZ and reads pages lazily',
      () async {
        final Directory temporary = await Directory.systemTemp.createTemp(
          'bookverse-comic-large-',
        );
        addTearDown(() => temporary.delete(recursive: true));
        final Uint8List pageBytes = _syntheticPngPage(16 * 1024);
        final List<_ZipEntryData> entries = <_ZipEntryData>[
          for (int page = 256; page >= 1; page--)
            _ZipEntryData(
              'pages/page${page.toString().padLeft(3, '0')}.png',
              pageBytes,
            ),
        ];
        final Uint8List archiveBytes = _storedZip(entries);
        final File file = File('${temporary.path}/synthetic.cbz');
        await file.writeAsBytes(archiveBytes, flush: true);
        final ComicDocument comic = await loader.load(
          file.path,
          _comicBook(archiveBytes),
        );

        expect(archiveBytes.length, greaterThan(4 * 1024 * 1024));
        expect(comic.pageCount, 256);
        expect(comic.pageNames.first, 'pages/page001.png');
        expect(comic.pageNames.last, 'pages/page256.png');
        expect(await comic.loadPage(127), pageBytes);
      },
    );

    test('reads one deflated CBZ page on demand', () async {
      final Directory temporary = await Directory.systemTemp.createTemp(
        'bookverse-comic-deflated-',
      );
      addTearDown(() => temporary.delete(recursive: true));
      final Uint8List pageBytes = _syntheticPngPage(4096);
      final Uint8List archiveBytes = _storedZip(<_ZipEntryData>[
        _ZipEntryData('pages/001.png', pageBytes, deflated: true),
      ]);
      final File file = File('${temporary.path}/deflated.cbz');
      await file.writeAsBytes(archiveBytes);
      final ComicDocument comic = await loader.load(
        file.path,
        _comicBook(archiveBytes),
      );

      expect(await comic.loadPage(0), pageBytes);
    });

    test(
      'bounds actual deflate expansion even when the ZIP size lies',
      () async {
        final Directory temporary = await Directory.systemTemp.createTemp(
          'bookverse-comic-bomb-',
        );
        addTearDown(() => temporary.delete(recursive: true));
        final Uint8List expandedPage = _syntheticPngPage(
          maximumComicPageBytes + 1,
        );
        final Uint8List archiveBytes = _storedZip(<_ZipEntryData>[
          _ZipEntryData(
            'pages/001.png',
            expandedPage,
            deflated: true,
            declaredSize: 8,
          ),
        ]);
        final File file = File('${temporary.path}/bomb.cbz');
        await file.writeAsBytes(archiveBytes);
        final ComicDocument comic = await loader.load(
          file.path,
          _comicBook(archiveBytes),
        );

        await expectLater(
          comic.loadPage(0),
          throwsA(isA<FileValidationException>()),
        );
      },
    );

    test(
      'rejects traversal paths and archives without allowed image types',
      () {
        final Uint8List traversal = _storedZip(<_ZipEntryData>[
          _ZipEntryData('../outside.png', _syntheticPngPage(32)),
        ]);
        final Uint8List gifOnly = _storedZip(<_ZipEntryData>[
          _ZipEntryData('page.gif', _syntheticPngPage(32)),
        ]);
        const BookFileValidator validator = BookFileValidator();

        expect(
          () => validator.validateBytes(traversal, _comicBook(traversal)),
          throwsA(isA<FileValidationException>()),
        );
        expect(
          () => validator.validateBytes(gifOnly, _comicBook(gifOnly)),
          throwsA(isA<FileValidationException>()),
        );
      },
    );

    test(
      'fails safely when an indexed page has a mismatched image signature',
      () async {
        final Directory temporary = await Directory.systemTemp.createTemp(
          'bookverse-comic-corrupt-',
        );
        addTearDown(() => temporary.delete(recursive: true));
        final Uint8List archiveBytes = _storedZip(<_ZipEntryData>[
          const _ZipEntryData('pages/001.png', <int>[1, 2, 3, 4]),
        ]);
        final File file = File('${temporary.path}/corrupt.cbz');
        await file.writeAsBytes(archiveBytes);
        final ComicDocument comic = await loader.load(
          file.path,
          _comicBook(archiveBytes),
        );

        await expectLater(
          comic.loadPage(0),
          throwsA(isA<FileValidationException>()),
        );
      },
    );

    test(
      'loads image folders with natural order and matching signatures',
      () async {
        final Directory temporary = await Directory.systemTemp.createTemp(
          'bookverse-comic-folder-',
        );
        addTearDown(() => temporary.delete(recursive: true));
        final Directory folder = Directory('${temporary.path}/pages')
          ..createSync();
        await File('${folder.path}/page10.png')
            .writeAsBytes(_syntheticPngPage(32));
        await File('${folder.path}/page2.png')
            .writeAsBytes(_syntheticPngPage(32));
        await File('${folder.path}/page1.png')
            .writeAsBytes(_syntheticPngPage(32));
        final ComicDocument comic = await loader.load(
          folder.path,
          _comicBook(Uint8List(0)),
        );

        expect(comic.pageNames, <String>[
          'page1.png',
          'page2.png',
          'page10.png',
        ]);
        expect(await comic.loadPage(1), _syntheticPngPage(32));
      },
    );
  });
}

Book _comicBook(Uint8List bytes) => Book(
  id: 'comic-fixture',
  title: 'Self-authored comic fixture',
  authors: const <String>['BookVerse test authors'],
  language: BookLanguage.en,
  category: 'Test fixture',
  description: 'Generated comic bytes for local tests.',
  coverUrl: null,
  format: BookFormat.cbz,
  fileUrl: 'https://fixtures.example/comic.cbz',
  fileSizeBytes: bytes.length,
  checksum: sha256.convert(bytes).toString(),
  source: 'Self-authored local test fixture',
  license: 'CC0-1.0',
  attribution: 'BookVerse generated test fixture',
  permissionStatus: 'Public domain dedication',
  addedAt: DateTime.utc(2026),
  downloadCount: null,
);

Uint8List _syntheticPngPage(int length) {
  const List<int> signature = <int>[
    0x89,
    0x50,
    0x4e,
    0x47,
    0x0d,
    0x0a,
    0x1a,
    0x0a,
  ];
  return Uint8List.fromList(<int>[
    ...signature,
    ...List<int>.generate(
      length - signature.length,
      (int index) => index % 251,
    ),
  ]);
}

class _ZipEntryData {
  const _ZipEntryData(
    this.name,
    this.bytes, {
    this.deflated = false,
    this.declaredSize,
  });

  final String name;
  final List<int> bytes;
  final bool deflated;
  final int? declaredSize;
}

Uint8List _storedZip(List<_ZipEntryData> entries) {
  final BytesBuilder localFiles = BytesBuilder(copy: false);
  final List<Uint8List> centralEntries = <Uint8List>[];
  int localOffset = 0;
  for (final _ZipEntryData entry in entries) {
    final List<int> name = utf8.encode(entry.name);
    final List<int> compressed = entry.deflated
        ? ZLibEncoder(raw: true).convert(entry.bytes)
        : entry.bytes;
    final int method = entry.deflated ? 8 : 0;
    final Uint8List local = Uint8List(30);
    final ByteData localData = ByteData.sublistView(local);
    localData.setUint32(0, 0x04034b50, Endian.little);
    localData.setUint16(4, 20, Endian.little);
    localData.setUint16(8, method, Endian.little);
    localData.setUint32(18, compressed.length, Endian.little);
    localData.setUint32(
      22,
      entry.declaredSize ?? entry.bytes.length,
      Endian.little,
    );
    localData.setUint16(26, name.length, Endian.little);
    localFiles
      ..add(local)
      ..add(name)
      ..add(compressed);

    final Uint8List central = Uint8List(46);
    final ByteData centralData = ByteData.sublistView(central);
    centralData.setUint32(0, 0x02014b50, Endian.little);
    centralData.setUint16(4, 20, Endian.little);
    centralData.setUint16(6, 20, Endian.little);
    centralData.setUint16(10, method, Endian.little);
    centralData.setUint32(20, compressed.length, Endian.little);
    centralData.setUint32(
      24,
      entry.declaredSize ?? entry.bytes.length,
      Endian.little,
    );
    centralData.setUint16(28, name.length, Endian.little);
    centralData.setUint32(42, localOffset, Endian.little);
    centralEntries.add(Uint8List.fromList(<int>[...central, ...name]));
    localOffset += local.length + name.length + compressed.length;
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

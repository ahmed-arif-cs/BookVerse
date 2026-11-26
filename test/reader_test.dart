import 'dart:io';
import 'dart:typed_data';

import 'package:bookverse/features/catalogue/domain/book.dart';
import 'package:bookverse/features/library/data/book_file_validator.dart';
import 'package:bookverse/features/reader/application/reader_preferences_provider.dart';
import 'package:bookverse/features/reader/data/reader_document_loader.dart';
import 'package:bookverse/features/reader/domain/reader_document.dart';
import 'package:crypto/crypto.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:shared_preferences/shared_preferences.dart';

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  group('reader positions', () {
    test('encodes and restores EPUB chapter offsets and PDF pages', () {
      expect(ReaderPosition.epubChapter('epub:3:128.50'), 3);
      expect(ReaderPosition.epubOffset('epub:3:128.50'), 128.5);
      expect(ReaderPosition.epubChapter('epub:128.50'), 0);
      expect(ReaderPosition.epubOffset('epub:128.50'), 128.5);
      expect(ReaderPosition.pdfPage('pdf:12'), 12);
      expect(ReaderPosition.pdfPage('pdf:invalid'), 1);
    });
  });

  group('offline document loading', () {
    const ReaderDocumentLoader loader = ReaderDocumentLoader();

    test('loads an English EPUB as inert plain text', () async {
      final List<ReaderChapter> chapters = await _loadFixture(
        loader,
        'reader_english.epub',
        BookLanguage.en,
        BookFormat.epub,
      );
      final String text = chapters
          .map((ReaderChapter item) => item.text)
          .join('\n');
      expect(text, contains('original English reader fixture'));
      expect(text, isNot(contains('fetch(')));
      expect(text, isNot(contains('invalid.example')));
    });

    test('loads an Urdu EPUB in its original RTL text', () async {
      final List<ReaderChapter> chapters = await _loadFixture(
        loader,
        'reader_urdu.epub',
        BookLanguage.ur,
        BookFormat.epub,
      );
      final String text = chapters
          .map((ReaderChapter item) => item.text)
          .join('\n');
      expect(text, contains('یہ BookVerse'));
      expect(text, isNot(contains('fetch(')));
      expect(text, isNot(contains('invalid.example')));
    });

    test('validates the self-authored PDF fixture', () async {
      final File file = File('test/fixtures/reader_sample.pdf');
      final Uint8List bytes = await file.readAsBytes();
      await loader.validatePdf(file, _book(bytes, BookFormat.pdf));
    });

    test('rejects a corrupt PDF before opening the native renderer', () async {
      final Directory directory = await Directory.systemTemp.createTemp(
        'bookverse-reader-corrupt-pdf-',
      );
      addTearDown(() => directory.delete(recursive: true));
      final Uint8List bytes = Uint8List.fromList(<int>[1, 2, 3, 4]);
      final File file = File('${directory.path}/corrupt.pdf');
      await file.writeAsBytes(bytes);

      await expectLater(
        loader.validatePdf(file, _book(bytes, BookFormat.pdf)),
        throwsA(isA<FileValidationException>()),
      );
    });

    test('rejects a corrupt EPUB without leaking a parser crash', () async {
      final Directory directory = await Directory.systemTemp.createTemp(
        'bookverse-reader-corrupt-',
      );
      addTearDown(() => directory.delete(recursive: true));
      final Uint8List bytes = Uint8List.fromList(<int>[1, 2, 3, 4]);
      final File file = File('${directory.path}/corrupt.epub');
      await file.writeAsBytes(bytes);

      await expectLater(
        loader.loadEpub(file, _book(bytes, BookFormat.epub)),
        throwsA(isA<FileValidationException>()),
      );
    });
  });

  group('reader preferences persistence', () {
    test('restores font and theme settings from local preferences', () async {
      SharedPreferences.setMockInitialValues(<String, Object>{});
      final ProviderContainer firstContainer = ProviderContainer();
      await firstContainer.read(readerPreferencesProvider.future);
      final ReaderPreferencesController firstController = firstContainer.read(
        readerPreferencesProvider.notifier,
      );
      await firstController.setFontSize(28);
      await firstController.setFontFamily(ReaderFontFamily.nastaliq);
      await firstController.setLineHeight(2.2);
      await firstController.setColorTheme(ReaderColorTheme.sepia);
      await firstController.setBrightness(0.8);
      firstContainer.dispose();

      final ProviderContainer restoredContainer = ProviderContainer();
      addTearDown(restoredContainer.dispose);
      final ReaderPreferences restored = await restoredContainer.read(
        readerPreferencesProvider.future,
      );
      expect(restored.fontSize, 28);
      expect(restored.fontFamily, ReaderFontFamily.nastaliq);
      expect(restored.lineHeight, 2.2);
      expect(restored.colorTheme, ReaderColorTheme.sepia);
      expect(restored.brightness, 0.8);
    });
  });
}

Future<List<ReaderChapter>> _loadFixture(
  ReaderDocumentLoader loader,
  String fixtureName,
  BookLanguage language,
  BookFormat format,
) async {
  final Directory directory = await Directory.systemTemp.createTemp(
    'bookverse-reader-fixture-',
  );
  addTearDown(() => directory.delete(recursive: true));
  final Uint8List bytes = await File('test/fixtures/$fixtureName')
      .readAsBytes();
  final File file = File('${directory.path}/$fixtureName');
  await file.writeAsBytes(bytes);
  return loader.loadEpub(file, _book(bytes, format, language: language));
}

Book _book(
  Uint8List bytes,
  BookFormat format, {
  BookLanguage language = BookLanguage.en,
}) => Book(
  id: 'reader-fixture',
  title: 'Self-authored reader fixture',
  authors: const <String>['BookVerse test authors'],
  language: language,
  category: 'Test fixture',
  description: 'Self-authored fixture for local reader tests.',
  coverUrl: null,
  format: format,
  fileUrl: 'https://fixtures.example/reader.${format.name}',
  fileSizeBytes: bytes.length,
  checksum: sha256.convert(bytes).toString(),
  source: 'Self-authored local test fixture',
  license: 'CC0-1.0',
  attribution: 'BookVerse test fixture, created in 2026',
  permissionStatus: 'Public domain dedication',
  addedAt: DateTime.utc(2026),
  downloadCount: null,
);

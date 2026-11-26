import 'package:bookverse/features/catalogue/data/mock_catalogue_repository.dart';
import 'package:bookverse/features/catalogue/domain/book.dart';
import 'package:bookverse/features/catalogue/domain/catalogue_query.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('Book JSON model', () {
    test('parses and serializes all fields', () {
      final Book book = Book.fromJson(_validBookJson());
      final Map<String, Object?> json = book.toJson();

      expect(book.id, 'sample-1');
      expect(book.authors, <String>['Sample Author']);
      expect(book.language, BookLanguage.en);
      expect(book.format, BookFormat.epub);
      expect(book.coverUrl, isNull);
      expect(book.downloadCount, 12);
      expect(json['source'], 'MOCK source');
      expect(json['license'], 'MOCK license');
      expect(json['attribution'], 'MOCK attribution');
      expect(json['permissionStatus'], 'MOCK status');
      expect(Book.fromJson(json).addedAt, book.addedAt);
      expect(() => book.authors.add('Another author'), throwsUnsupportedError);
    });

    test('rejects missing or blank license metadata fields', () {
      for (final String field in <String>[
        'source',
        'license',
        'attribution',
        'permissionStatus',
      ]) {
        final Map<String, Object?> json = _validBookJson()..remove(field);
        expect(
          () => Book.fromJson(json),
          throwsFormatException,
          reason: '$field is required',
        );
      }
      for (final String field in <String>[
        'source',
        'license',
        'attribution',
        'permissionStatus',
      ]) {
        final Map<String, Object?> json = _validBookJson()..[field] = '  ';
        expect(
          () => Book.fromJson(json),
          throwsFormatException,
          reason: '$field cannot be blank',
        );
      }
    });

    test('rejects invalid language, format, and malformed data', () {
      final Map<String, Object?> invalidLanguage = _validBookJson()
        ..['language'] = 'fr';
      final Map<String, Object?> invalidFormat = _validBookJson()
        ..['format'] = 'txt';
      final Map<String, Object?> invalidSize = _validBookJson()
        ..['fileSizeBytes'] = -1;

      expect(() => Book.fromJson(invalidLanguage), throwsFormatException);
      expect(() => Book.fromJson(invalidFormat), throwsFormatException);
      expect(() => Book.fromJson(invalidSize), throwsFormatException);
    });
  });

  group('MockCatalogueRepository', () {
    final MockCatalogueRepository repository = MockCatalogueRepository();

    test('returns clearly marked mock shelves and a book by id', () async {
      final CatalogueHome home = await repository.getHome();
      final Book? book = await repository.getBook('sample-1');

      expect(home.recentlyAdded, isNotEmpty);
      expect(
        home.urduClassics.every(
          (Book item) => item.language == BookLanguage.ur,
        ),
        isTrue,
      );
      expect(
        home.freeEnglishNovels.every(
          (Book item) => item.language == BookLanguage.en,
        ),
        isTrue,
      );
      expect(
        home.recentlyAdded.every((Book item) => item.source.startsWith('MOCK')),
        isTrue,
      );
      expect(book?.title, 'Sample Book 1');
      expect(await repository.getBook('missing'), isNull);
    });

    test('applies query, filters, and one-based paging', () async {
      final CataloguePage pageOne = await repository.search(
        query: '',
        filters: const CatalogueFilters(
          language: BookLanguage.en,
          category: 'Novels',
          freeOnly: true,
          publicDomainOnly: true,
          format: BookFormat.epub,
        ),
        page: 1,
        pageSize: 1,
      );
      final CataloguePage pageTwo = await repository.search(
        query: 'sample book',
        filters: const CatalogueFilters(language: BookLanguage.en),
        page: 2,
        pageSize: 1,
      );

      expect(pageOne.books, hasLength(1));
      expect(pageOne.books.single.title, 'Sample Book 1');
      expect(pageOne.hasMore, isFalse);
      expect(pageTwo.books.single.title, 'Sample Book 3');
      expect(pageTwo.totalCount, 4);
    });

    test('rejects invalid page arguments', () async {
      await expectLater(
        repository.search(
          query: '',
          filters: const CatalogueFilters(),
          page: 0,
          pageSize: 4,
        ),
        throwsArgumentError,
      );
    });
  });
}

Map<String, Object?> _validBookJson() => <String, Object?>{
  'id': 'sample-1',
  'title': 'Sample Book 1',
  'authors': <String>['Sample Author'],
  'language': 'en',
  'category': 'Novels',
  'description': 'MOCK description',
  'coverUrl': null,
  'format': 'epub',
  'fileUrl': 'mock://sample-1',
  'fileSizeBytes': 1024,
  'checksum': 'MOCK-checksum',
  'source': 'MOCK source',
  'license': 'MOCK license',
  'attribution': 'MOCK attribution',
  'permissionStatus': 'MOCK status',
  'addedAt': '2026-01-01T00:00:00.000Z',
  'downloadCount': 12,
};

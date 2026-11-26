import '../domain/book.dart';
import '../domain/catalogue_query.dart';
import '../domain/catalogue_repository.dart';

class MockCatalogueRepository implements CatalogueRepository {
  MockCatalogueRepository() : _books = _mockBooks;

  final List<Book> _books;

  static final List<Book> _mockBooks = List<Book>.unmodifiable(<Book>[
    _mockBook(
      id: 'sample-1',
      title: 'Sample Book 1',
      authors: <String>['Sample Author A'],
      language: BookLanguage.en,
      category: 'Novels',
      description: 'MOCK description for the first sample novel.',
      format: BookFormat.epub,
      daysAgo: 1,
    ),
    _mockBook(
      id: 'sample-2',
      title: 'Sample Book 2',
      authors: <String>['Sample Author B'],
      language: BookLanguage.ur,
      category: 'Poetry',
      description: 'MOCK description for the second sample book.',
      format: BookFormat.pdf,
      daysAgo: 2,
    ),
    _mockBook(
      id: 'sample-3',
      title: 'Sample Book 3',
      authors: <String>['Sample Author C'],
      language: BookLanguage.en,
      category: 'Stories',
      description: 'MOCK description for the third sample book.',
      format: BookFormat.epub,
      daysAgo: 3,
    ),
    _mockBook(
      id: 'sample-4',
      title: 'Sample Book 4',
      authors: <String>['Sample Author D'],
      language: BookLanguage.ur,
      category: 'Novels',
      description: 'MOCK description for the fourth sample book.',
      format: BookFormat.pdf,
      daysAgo: 4,
    ),
    _mockBook(
      id: 'sample-5',
      title: 'Sample Book 5',
      authors: <String>['Sample Author E'],
      language: BookLanguage.en,
      category: 'Comics',
      description: 'MOCK description for the fifth sample book.',
      format: BookFormat.cbz,
      daysAgo: 5,
    ),
    _mockBook(
      id: 'sample-6',
      title: 'Sample Book 6',
      authors: <String>['Sample Author F'],
      language: BookLanguage.ur,
      category: 'Stories',
      description: 'MOCK description for the sixth sample book.',
      format: BookFormat.epub,
      daysAgo: 6,
    ),
    _mockBook(
      id: 'sample-7',
      title: 'Sample Book 7',
      authors: <String>['Sample Author G'],
      language: BookLanguage.en,
      category: 'Novels',
      description: 'MOCK description for the seventh sample book.',
      format: BookFormat.pdf,
      daysAgo: 7,
    ),
    _mockBook(
      id: 'sample-8',
      title: 'Sample Book 8',
      authors: <String>['Sample Author H'],
      language: BookLanguage.ur,
      category: 'Poetry',
      description: 'MOCK description for the eighth sample book.',
      format: BookFormat.epub,
      daysAgo: 8,
    ),
  ]);

  @override
  Future<CatalogueHome> getHome({BookLanguage? language}) async {
    final List<Book> recentlyAdded = _books
        .where((Book book) => language == null || book.language == language)
        .take(5)
        .toList();
    return CatalogueHome(
      recentlyAdded: recentlyAdded,
      urduClassics: _books
          .where(
            (Book book) =>
                book.language == BookLanguage.ur &&
                (language == null || language == BookLanguage.ur),
          )
          .take(5)
          .toList(),
      freeEnglishNovels: _books
          .where(
            (Book book) =>
                book.language == BookLanguage.en &&
                book.category == 'Novels' &&
                book.isFree &&
                (language == null || language == BookLanguage.en),
          )
          .take(5)
          .toList(),
    );
  }

  @override
  Future<CataloguePage> search({
    required String query,
    required CatalogueFilters filters,
    required int page,
    required int pageSize,
  }) async {
    if (page < 1 || pageSize < 1) {
      throw ArgumentError('page and pageSize must be positive.');
    }

    final String normalizedQuery = query.trim().toLowerCase();
    final List<Book> matches = _books.where((Book book) {
      final bool textMatches =
          normalizedQuery.isEmpty ||
          book.title.toLowerCase().contains(normalizedQuery) ||
          book.authorLabel.toLowerCase().contains(normalizedQuery) ||
          book.description.toLowerCase().contains(normalizedQuery) ||
          book.category.toLowerCase().contains(normalizedQuery);
      return textMatches && filters.matches(book);
    }).toList();
    final int start = (page - 1) * pageSize;
    final List<Book> currentPage = start >= matches.length
        ? <Book>[]
        : matches.skip(start).take(pageSize).toList();

    return CataloguePage(books: currentPage, totalCount: matches.length);
  }

  @override
  Future<Book?> getBook(String id) async {
    for (final Book book in _books) {
      if (book.id == id) {
        return book;
      }
    }
    return null;
  }
}

Book _mockBook({
  required String id,
  required String title,
  required List<String> authors,
  required BookLanguage language,
  required String category,
  required String description,
  required BookFormat format,
  required int daysAgo,
}) {
  return Book(
    id: id,
    title: title,
    authors: authors,
    language: language,
    category: category,
    description: description,
    coverUrl: null,
    format: format,
    fileUrl: 'mock://catalogue/$id',
    fileSizeBytes: 1024 * daysAgo,
    checksum: 'MOCK-$id',
    source: 'MOCK source — TODO: replace with a verified catalogue source',
    license: 'MOCK — Public Domain (fictional; not a real license claim)',
    attribution: 'MOCK fixture; no real author or source',
    permissionStatus: 'MOCK — no real permission has been granted',
    addedAt: DateTime.utc(2026, 1, 1).subtract(Duration(days: daysAgo)),
    downloadCount: daysAgo * 10,
  );
}

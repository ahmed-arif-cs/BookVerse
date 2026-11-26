import 'book.dart';

class CatalogueFilters {
  const CatalogueFilters({
    this.language,
    this.category,
    this.freeOnly = false,
    this.publicDomainOnly = false,
    this.format,
  });

  final BookLanguage? language;
  final String? category;
  final bool freeOnly;
  final bool publicDomainOnly;
  final BookFormat? format;

  CatalogueFilters copyWith({
    BookLanguage? language,
    String? category,
    bool? freeOnly,
    bool? publicDomainOnly,
    BookFormat? format,
    bool clearLanguage = false,
    bool clearCategory = false,
    bool clearFormat = false,
  }) {
    return CatalogueFilters(
      language: clearLanguage ? null : language ?? this.language,
      category: clearCategory ? null : category ?? this.category,
      freeOnly: freeOnly ?? this.freeOnly,
      publicDomainOnly: publicDomainOnly ?? this.publicDomainOnly,
      format: clearFormat ? null : format ?? this.format,
    );
  }

  @override
  bool operator ==(Object other) =>
      other is CatalogueFilters &&
      other.language == language &&
      other.category == category &&
      other.freeOnly == freeOnly &&
      other.publicDomainOnly == publicDomainOnly &&
      other.format == format;

  @override
  int get hashCode =>
      Object.hash(language, category, freeOnly, publicDomainOnly, format);

  bool matches(Book book) {
    if (language != null && book.language != language) {
      return false;
    }
    if (category != null &&
        category!.isNotEmpty &&
        book.category.toLowerCase() != category!.toLowerCase()) {
      return false;
    }
    if (freeOnly && !book.isFree) {
      return false;
    }
    if (publicDomainOnly && !book.isPublicDomain) {
      return false;
    }
    if (format != null && book.format != format) {
      return false;
    }
    return true;
  }
}

class CataloguePage {
  CataloguePage({required List<Book> books, required this.totalCount})
    : books = List<Book>.unmodifiable(books);

  final List<Book> books;
  final int totalCount;

  bool get hasMore => books.length < totalCount;
}

class CatalogueHome {
  CatalogueHome({
    required List<Book> recentlyAdded,
    required List<Book> urduClassics,
    required List<Book> freeEnglishNovels,
  }) : recentlyAdded = List<Book>.unmodifiable(recentlyAdded),
       urduClassics = List<Book>.unmodifiable(urduClassics),
       freeEnglishNovels = List<Book>.unmodifiable(freeEnglishNovels);

  final List<Book> recentlyAdded;
  final List<Book> urduClassics;
  final List<Book> freeEnglishNovels;
}

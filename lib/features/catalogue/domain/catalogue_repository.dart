import 'book.dart';
import 'catalogue_query.dart';

abstract interface class CatalogueRepository {
  Future<CatalogueHome> getHome({BookLanguage? language});

  Future<CataloguePage> search({
    required String query,
    required CatalogueFilters filters,
    required int page,
    required int pageSize,
  });

  Future<Book?> getBook(String id);
}

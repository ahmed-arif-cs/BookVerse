import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../data/mock_catalogue_repository.dart';
import '../domain/book.dart';
import '../domain/catalogue_query.dart';
import '../domain/catalogue_repository.dart';

final Provider<CatalogueRepository> catalogueRepositoryProvider =
    Provider<CatalogueRepository>((Ref ref) => MockCatalogueRepository());

final homeCatalogueProvider =
    FutureProvider.family<CatalogueHome, BookLanguage?>(
      (Ref ref, BookLanguage? language) =>
          ref.watch(catalogueRepositoryProvider).getHome(language: language),
    );

final catalogueSearchProvider =
    FutureProvider.family<CataloguePage, SearchRequest>(
      (Ref ref, SearchRequest request) => ref
          .watch(catalogueRepositoryProvider)
          .search(
            query: request.query,
            filters: request.filters,
            page: request.page,
            pageSize: request.pageSize,
          ),
    );

final catalogueBookProvider = FutureProvider.family<Book?, String>(
  (Ref ref, String id) => ref.watch(catalogueRepositoryProvider).getBook(id),
);

final NotifierProvider<HomeLanguageController, BookLanguage?>
homeLanguageProvider = NotifierProvider<HomeLanguageController, BookLanguage?>(
  HomeLanguageController.new,
);

class HomeLanguageController extends Notifier<BookLanguage?> {
  @override
  BookLanguage? build() => null;

  void select(BookLanguage? language) {
    state = language;
  }
}

final NotifierProvider<CatalogueSearchController, SearchRequest>
searchControllerProvider =
    NotifierProvider<CatalogueSearchController, SearchRequest>(
      CatalogueSearchController.new,
    );

class CatalogueSearchController extends Notifier<SearchRequest> {
  Timer? _debounce;

  @override
  SearchRequest build() {
    ref.onDispose(() => _debounce?.cancel());
    return const SearchRequest();
  }

  void setQueryDebounced(String query) {
    _debounce?.cancel();
    _debounce = Timer(const Duration(milliseconds: 300), () {
      state = state.copyWith(query: query, page: 1);
    });
  }

  void setFilters(CatalogueFilters filters) {
    state = state.copyWith(filters: filters, page: 1);
  }

  void setPage(int page) {
    state = state.copyWith(page: page);
  }
}

class SearchRequest {
  const SearchRequest({
    this.query = '',
    this.filters = const CatalogueFilters(),
    this.page = 1,
    this.pageSize = 4,
  });

  final String query;
  final CatalogueFilters filters;
  final int page;
  final int pageSize;

  SearchRequest copyWith({
    String? query,
    CatalogueFilters? filters,
    int? page,
  }) {
    return SearchRequest(
      query: query ?? this.query,
      filters: filters ?? this.filters,
      page: page ?? this.page,
      pageSize: pageSize,
    );
  }

  @override
  bool operator ==(Object other) =>
      other is SearchRequest &&
      other.query == query &&
      other.filters == filters &&
      other.page == page &&
      other.pageSize == pageSize;

  @override
  int get hashCode => Object.hash(query, filters, page, pageSize);
}

enum CatalogueDebugState { automatic, loading, empty, error, offline }

final NotifierProvider<CatalogueDebugController, CatalogueDebugState>
catalogueDebugProvider =
    NotifierProvider<CatalogueDebugController, CatalogueDebugState>(
      CatalogueDebugController.new,
    );

class CatalogueDebugController extends Notifier<CatalogueDebugState> {
  @override
  CatalogueDebugState build() => CatalogueDebugState.automatic;

  void select(CatalogueDebugState selected) {
    state = selected;
  }
}

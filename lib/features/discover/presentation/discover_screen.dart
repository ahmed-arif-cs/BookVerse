import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../core/theme/app_theme.dart';
import '../../catalogue/application/catalogue_providers.dart';
import '../../catalogue/domain/book.dart';
import '../../catalogue/domain/catalogue_query.dart';
import '../../catalogue/presentation/catalogue_book_card.dart';
import '../../catalogue/presentation/catalogue_debug_controls.dart';
import '../../../shared/widgets/empty_state.dart';
import '../../../shared/widgets/error_state.dart';
import '../../../shared/widgets/loading_skeleton.dart';
import '../../../shared/widgets/pill_button.dart';

class DiscoverScreen extends ConsumerWidget {
  const DiscoverScreen({super.key});

  static const List<String> _categories = <String>[
    'Poetry',
    'Novels',
    'Stories',
    'Comics',
  ];

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final SearchRequest request = ref.watch(searchControllerProvider);
    final AsyncValue<CataloguePage> results = ref.watch(
      catalogueSearchProvider(request),
    );
    final CatalogueDebugState debugState = ref.watch(catalogueDebugProvider);
    final CatalogueSearchController controller = ref.read(
      searchControllerProvider.notifier,
    );

    return Padding(
      padding: const EdgeInsets.fromLTRB(
        AppSpacing.pageHorizontal,
        AppSpacing.medium,
        AppSpacing.pageHorizontal,
        AppSpacing.medium,
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: <Widget>[
          const CatalogueDebugControls(),
          TextField(
            key: const ValueKey<String>('discover-search'),
            onChanged: controller.setQueryDebounced,
            decoration: InputDecoration(
              hintText: 'Search books, authors, or topics',
              prefixIcon: const Icon(Icons.search),
              border: OutlineInputBorder(
                borderRadius: BorderRadius.circular(AppRadii.pill),
              ),
              suffixIcon: request.query.isEmpty
                  ? null
                  : IconButton(
                      tooltip: 'Clear search',
                      onPressed: () => controller.setQueryDebounced(''),
                      icon: const Icon(Icons.close),
                    ),
            ),
          ),
          const SizedBox(height: AppSpacing.small),
          _CategoryFilters(request: request, controller: controller),
          const SizedBox(height: AppSpacing.small),
          _CatalogueFilters(request: request, controller: controller),
          const SizedBox(height: AppSpacing.small),
          Expanded(
            child: _SearchResults(
              request: request,
              results: results,
              debugState: debugState,
              onRetry: () => ref.invalidate(catalogueSearchProvider(request)),
              onPageChanged: controller.setPage,
            ),
          ),
        ],
      ),
    );
  }
}

class _CategoryFilters extends StatelessWidget {
  const _CategoryFilters({required this.request, required this.controller});

  final SearchRequest request;
  final CatalogueSearchController controller;

  @override
  Widget build(BuildContext context) {
    return SingleChildScrollView(
      scrollDirection: Axis.horizontal,
      child: Row(
        children: <Widget>[
          for (final String category in <String>[
            'All categories',
            ...DiscoverScreen._categories,
          ])
            Padding(
              padding: const EdgeInsetsDirectional.only(end: AppSpacing.small),
              child: ChoiceChip(
                label: Text(category),
                selected: category == 'All categories'
                    ? request.filters.category == null
                    : request.filters.category == category,
                onSelected: (bool selected) {
                  if (selected) {
                    controller.setFilters(
                      request.filters.copyWith(
                        category: category == 'All categories'
                            ? null
                            : category,
                        clearCategory: category == 'All categories',
                      ),
                    );
                  }
                },
              ),
            ),
        ],
      ),
    );
  }
}

class _CatalogueFilters extends StatelessWidget {
  const _CatalogueFilters({required this.request, required this.controller});

  final SearchRequest request;
  final CatalogueSearchController controller;

  @override
  Widget build(BuildContext context) {
    return Wrap(
      spacing: AppSpacing.small,
      runSpacing: AppSpacing.small,
      crossAxisAlignment: WrapCrossAlignment.center,
      children: <Widget>[
        DropdownButton<BookLanguage?>(
          key: const ValueKey<String>('filter-language'),
          value: request.filters.language,
          underline: const SizedBox.shrink(),
          hint: const Text('Language'),
          items: const <DropdownMenuItem<BookLanguage?>>[
            DropdownMenuItem<BookLanguage?>(
              value: null,
              child: Text('All languages'),
            ),
            DropdownMenuItem<BookLanguage?>(
              value: BookLanguage.ur,
              child: Text('Urdu'),
            ),
            DropdownMenuItem<BookLanguage?>(
              value: BookLanguage.en,
              child: Text('English'),
            ),
          ],
          onChanged: (BookLanguage? value) => controller.setFilters(
            request.filters.copyWith(
              language: value,
              clearLanguage: value == null,
            ),
          ),
        ),
        FilterChip(
          label: const Text('Free'),
          selected: request.filters.freeOnly,
          onSelected: (bool selected) => controller.setFilters(
            request.filters.copyWith(freeOnly: selected),
          ),
        ),
        FilterChip(
          label: const Text('Public Domain'),
          selected: request.filters.publicDomainOnly,
          onSelected: (bool selected) => controller.setFilters(
            request.filters.copyWith(publicDomainOnly: selected),
          ),
        ),
        DropdownButton<BookFormat?>(
          key: const ValueKey<String>('filter-format'),
          value: request.filters.format,
          underline: const SizedBox.shrink(),
          hint: const Text('Format'),
          items: const <DropdownMenuItem<BookFormat?>>[
            DropdownMenuItem<BookFormat?>(
              value: null,
              child: Text('Any format'),
            ),
            DropdownMenuItem<BookFormat?>(
              value: BookFormat.epub,
              child: Text('EPUB'),
            ),
            DropdownMenuItem<BookFormat?>(
              value: BookFormat.pdf,
              child: Text('PDF'),
            ),
            DropdownMenuItem<BookFormat?>(
              value: BookFormat.cbz,
              child: Text('CBZ'),
            ),
          ],
          onChanged: (BookFormat? value) => controller.setFilters(
            request.filters.copyWith(format: value, clearFormat: value == null),
          ),
        ),
      ],
    );
  }
}

class _SearchResults extends StatelessWidget {
  const _SearchResults({
    required this.request,
    required this.results,
    required this.debugState,
    required this.onRetry,
    required this.onPageChanged,
  });

  final SearchRequest request;
  final AsyncValue<CataloguePage> results;
  final CatalogueDebugState debugState;
  final VoidCallback onRetry;
  final ValueChanged<int> onPageChanged;

  @override
  Widget build(BuildContext context) {
    if (debugState == CatalogueDebugState.loading) {
      return const LoadingSkeleton(lines: 5);
    }
    if (debugState == CatalogueDebugState.empty) {
      return const EmptyState(
        title: 'No matching books',
        description: 'Adjust your search or filters and try again.',
      );
    }
    if (debugState == CatalogueDebugState.error) {
      return _SearchErrorState(onRetry: onRetry);
    }

    return results.when(
      loading: () => const LoadingSkeleton(lines: 5),
      error: (Object error, StackTrace stackTrace) =>
          _SearchErrorState(onRetry: onRetry),
      data: (CataloguePage page) {
        if (page.books.isEmpty) {
          return const EmptyState(
            title: 'No matching books',
            description: 'Adjust your search or filters and try again.',
          );
        }
        return Column(
          children: <Widget>[
            if (debugState == CatalogueDebugState.offline)
              Container(
                width: double.infinity,
                margin: const EdgeInsets.only(bottom: AppSpacing.small),
                padding: const EdgeInsets.all(AppSpacing.small),
                decoration: BoxDecoration(
                  color: AppColors.secondary,
                  borderRadius: BorderRadius.circular(AppRadii.card),
                ),
                child: const Text('Offline simulation · showing MOCK fixtures'),
              ),
            Expanded(
              child: GridView.builder(
                key: const ValueKey<String>('discover-results'),
                itemCount: page.books.length,
                gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
                  crossAxisCount: 2,
                  mainAxisSpacing: AppSpacing.small,
                  crossAxisSpacing: AppSpacing.small,
                  childAspectRatio: 0.66,
                ),
                itemBuilder: (BuildContext context, int index) {
                  final Book book = page.books[index];
                  return CatalogueBookCard(
                    book: book,
                    onTap: () => context.push('/book/${book.id}'),
                  );
                },
              ),
            ),
            Padding(
              padding: const EdgeInsets.only(top: AppSpacing.small),
              child: Row(
                mainAxisAlignment: MainAxisAlignment.spaceBetween,
                children: <Widget>[
                  Text('Page ${request.page} · ${page.totalCount} results'),
                  Row(
                    children: <Widget>[
                      IconButton(
                        tooltip: 'Previous page',
                        onPressed: request.page > 1
                            ? () => onPageChanged(request.page - 1)
                            : null,
                        icon: const Icon(Icons.chevron_left),
                      ),
                      IconButton(
                        tooltip: 'Next page',
                        onPressed: page.hasMore
                            ? () => onPageChanged(request.page + 1)
                            : null,
                        icon: const Icon(Icons.chevron_right),
                      ),
                    ],
                  ),
                ],
              ),
            ),
          ],
        );
      },
    );
  }
}

class _SearchErrorState extends StatelessWidget {
  const _SearchErrorState({required this.onRetry});

  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    return SingleChildScrollView(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: <Widget>[
          const ErrorState(
            title: 'Search is unavailable',
            description: 'Please retry loading the sample catalogue.',
          ),
          PillButton(label: 'Retry', onPressed: onRetry),
        ],
      ),
    );
  }
}

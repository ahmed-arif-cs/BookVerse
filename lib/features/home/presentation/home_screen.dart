import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../core/theme/app_theme.dart';
import '../../../features/catalogue/application/catalogue_providers.dart';
import '../../../features/catalogue/domain/book.dart';
import '../../../features/catalogue/domain/catalogue_query.dart';
import '../../../features/catalogue/presentation/catalogue_book_card.dart';
import '../../../features/catalogue/presentation/catalogue_debug_controls.dart';
import '../../../features/library/application/library_providers.dart';
import '../../../shared/widgets/app_card.dart';
import '../../../shared/widgets/empty_state.dart';
import '../../../shared/widgets/error_state.dart';
import '../../../shared/widgets/loading_skeleton.dart';
import '../../../shared/widgets/pill_button.dart';
import '../../../shared/widgets/section_header.dart';

class HomeScreen extends ConsumerWidget {
  const HomeScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final BookLanguage? language = ref.watch(homeLanguageProvider);
    final AsyncValue<CatalogueHome> catalogue = ref.watch(
      homeCatalogueProvider(language),
    );
    final CatalogueDebugState debugState = ref.watch(catalogueDebugProvider);

    return ListView(
      padding: const EdgeInsets.fromLTRB(
        AppSpacing.pageHorizontal,
        AppSpacing.large,
        AppSpacing.pageHorizontal,
        AppSpacing.xxlarge,
      ),
      children: <Widget>[
        const CatalogueDebugControls(),
        Text(
          'YOUR PERSONAL READING SPACE',
          style: Theme.of(context).textTheme.labelLarge
              ?.copyWith(color: AppColors.primaryDark, letterSpacing: 1.4),
        ),
        const SizedBox(height: AppSpacing.small),
        Text(
          'Find a story worth staying for.',
          style: Theme.of(context).textTheme.headlineMedium,
        ),
        const SizedBox(height: AppSpacing.large),
        const _ContinueReadingCard(),
        const SizedBox(height: AppSpacing.large),
        _LanguageChips(
          selected: language,
          onSelected: (BookLanguage? value) =>
              ref.read(homeLanguageProvider.notifier).select(value),
        ),
        const SizedBox(height: AppSpacing.large),
        if (debugState == CatalogueDebugState.loading)
          const LoadingSkeleton(lines: 5)
        else if (debugState == CatalogueDebugState.empty)
          const EmptyState(
            title: 'No books to show',
            description: 'Try another language or check back later.',
          )
        else if (debugState == CatalogueDebugState.error)
          _HomeErrorState(onRetry: () => _retryHome(ref, language))
        else
          catalogue.when(
            loading: () => const LoadingSkeleton(lines: 5),
            error: (Object error, StackTrace stackTrace) =>
                _HomeErrorState(onRetry: () => _retryHome(ref, language)),
            data: (CatalogueHome home) => _HomeShelves(
              home: home,
              showOffline: debugState == CatalogueDebugState.offline,
            ),
          ),
      ],
    );
  }

  void _retryHome(WidgetRef ref, BookLanguage? language) {
    ref.invalidate(homeCatalogueProvider(language));
  }
}

class _ContinueReadingCard extends ConsumerWidget {
  const _ContinueReadingCard();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final AsyncValue<Book?> progress = ref.watch(continueReadingProvider);
    return AppCard(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: <Widget>[
          Text(
            'CONTINUE READING',
            style: Theme.of(context).textTheme.labelLarge
                ?.copyWith(color: AppColors.primaryDark, letterSpacing: 1),
          ),
          const SizedBox(height: AppSpacing.medium),
          progress.when(
            loading: () => const LoadingSkeleton(lines: 2),
            error: (Object error, StackTrace stackTrace) => const EmptyState(
              title: 'Your reading journey starts here',
              description: 'Books you read will appear here.',
              icon: Icons.menu_book_outlined,
            ),
            data: (Book? book) => book == null
                ? const EmptyState(
                    title: 'Your reading journey starts here',
                    description: 'Books you read will appear here.',
                    icon: Icons.menu_book_outlined,
                  )
                : ListTile(
                    contentPadding: EdgeInsets.zero,
                    leading: const Icon(Icons.menu_book_outlined),
                    title: Text(book.title),
                    subtitle: Text(book.authorLabel),
                    trailing: const Icon(Icons.arrow_forward),
                    onTap: () => context.push('/reader/${book.id}'),
                  ),
          ),
        ],
      ),
    );
  }
}

class _LanguageChips extends StatelessWidget {
  const _LanguageChips({required this.selected, required this.onSelected});

  final BookLanguage? selected;
  final ValueChanged<BookLanguage?> onSelected;

  @override
  Widget build(BuildContext context) {
    return Wrap(
      spacing: AppSpacing.small,
      children: <Widget>[
        for (final (String label, BookLanguage? language)
            in <(String, BookLanguage?)>[
              ('All', null),
              ('Urdu', BookLanguage.ur),
              ('English', BookLanguage.en),
            ])
          FilterChip(
            label: Text(label),
            selected: selected == language,
            onSelected: (bool value) {
              if (value) {
                onSelected(language);
              }
            },
          ),
      ],
    );
  }
}

class _HomeShelves extends StatelessWidget {
  const _HomeShelves({required this.home, required this.showOffline});

  final CatalogueHome home;
  final bool showOffline;

  @override
  Widget build(BuildContext context) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: <Widget>[
        if (showOffline)
          const _OfflineNotice(
            message: 'Offline simulation · showing MOCK fixtures',
          ),
        _Shelf(title: 'Recently Added', books: home.recentlyAdded),
        const SizedBox(height: AppSpacing.large),
        _Shelf(title: 'Urdu Classics', books: home.urduClassics),
        const SizedBox(height: AppSpacing.large),
        _Shelf(title: 'Free English Novels', books: home.freeEnglishNovels),
      ],
    );
  }
}

class _Shelf extends StatelessWidget {
  const _Shelf({required this.title, required this.books});

  final String title;
  final List<Book> books;

  @override
  Widget build(BuildContext context) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: <Widget>[
        SectionHeader(title: title),
        const SizedBox(height: AppSpacing.small),
        if (books.isEmpty)
          const Padding(
            padding: EdgeInsets.symmetric(vertical: AppSpacing.large),
            child: Text('No sample items in this shelf.'),
          )
        else
          SizedBox(
            height: 224,
            child: ListView.separated(
              scrollDirection: Axis.horizontal,
              itemCount: books.length,
              separatorBuilder: (BuildContext context, int index) =>
                  const SizedBox(width: AppSpacing.small),
              itemBuilder: (BuildContext context, int index) {
                final Book book = books[index];
                return SizedBox(
                  width: 148,
                  child: CatalogueBookCard(
                    book: book,
                    compact: true,
                    onTap: () => context.push('/book/${book.id}'),
                  ),
                );
              },
            ),
          ),
      ],
    );
  }
}

class _HomeErrorState extends StatelessWidget {
  const _HomeErrorState({required this.onRetry});

  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    return Column(
      children: <Widget>[
        const ErrorState(
          title: 'Could not load the catalogue',
          description: 'Please try again.',
        ),
        PillButton(label: 'Retry', onPressed: onRetry),
      ],
    );
  }
}

class _OfflineNotice extends StatelessWidget {
  const _OfflineNotice({required this.message});

  final String message;

  @override
  Widget build(BuildContext context) {
    return Container(
      width: double.infinity,
      margin: const EdgeInsets.only(bottom: AppSpacing.large),
      padding: const EdgeInsets.all(AppSpacing.medium),
      decoration: BoxDecoration(
        color: AppColors.secondary,
        borderRadius: BorderRadius.circular(AppRadii.card),
      ),
      child: Text(message, style: Theme.of(context).textTheme.labelLarge),
    );
  }
}

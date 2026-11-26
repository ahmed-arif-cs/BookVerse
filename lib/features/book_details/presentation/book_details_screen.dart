import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/theme/app_theme.dart';
import '../../../features/catalogue/application/catalogue_providers.dart';
import '../../../features/catalogue/domain/book.dart';
import '../../../features/catalogue/presentation/book_cover.dart';
import '../../../features/catalogue/presentation/catalogue_debug_controls.dart';
import '../../../shared/widgets/empty_state.dart';
import '../../../shared/widgets/error_state.dart';
import '../../../shared/widgets/loading_skeleton.dart';
import '../../../shared/widgets/pill_button.dart';

class BookDetailsScreen extends ConsumerWidget {
  const BookDetailsScreen({required this.bookId, super.key});

  final String bookId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final AsyncValue<Book?> bookState = ref.watch(
      catalogueBookProvider(bookId),
    );
    final CatalogueDebugState debugState = ref.watch(catalogueDebugProvider);

    if (debugState == CatalogueDebugState.loading) {
      return const Padding(
        padding: EdgeInsets.all(AppSpacing.pageHorizontal),
        child: LoadingSkeleton(lines: 7),
      );
    }
    if (debugState == CatalogueDebugState.empty) {
      return const EmptyState(
        title: 'Book not found',
        description: 'This sample book is not available in the catalogue.',
      );
    }
    if (debugState == CatalogueDebugState.error) {
      return _DetailsErrorState(
        onRetry: () => ref.invalidate(catalogueBookProvider(bookId)),
      );
    }

    return bookState.when(
      loading: () => const Padding(
        padding: EdgeInsets.all(AppSpacing.pageHorizontal),
        child: LoadingSkeleton(lines: 7),
      ),
      error: (Object error, StackTrace stackTrace) => _DetailsErrorState(
        onRetry: () => ref.invalidate(catalogueBookProvider(bookId)),
      ),
      data: (Book? book) => book == null
          ? const EmptyState(
              title: 'Book not found',
              description:
                  'This sample book is not available in the catalogue.',
            )
          : _BookDetails(
              book: book,
              showOffline: debugState == CatalogueDebugState.offline,
            ),
    );
  }
}

class _BookDetails extends StatelessWidget {
  const _BookDetails({required this.book, required this.showOffline});

  final Book book;
  final bool showOffline;

  @override
  Widget build(BuildContext context) {
    return ListView(
      padding: const EdgeInsets.all(AppSpacing.pageHorizontal),
      children: <Widget>[
        const CatalogueDebugControls(),
        if (showOffline)
          Container(
            margin: const EdgeInsets.only(bottom: AppSpacing.large),
            padding: const EdgeInsets.all(AppSpacing.medium),
            decoration: BoxDecoration(
              color: AppColors.secondary,
              borderRadius: BorderRadius.circular(AppRadii.card),
            ),
            child: const Text('Offline simulation · showing MOCK details'),
          ),
        Center(
          child: SizedBox(
            width: 208,
            child: AspectRatio(aspectRatio: 0.68, child: BookCover(book: book)),
          ),
        ),
        const SizedBox(height: AppSpacing.large),
        Text(book.title, style: Theme.of(context).textTheme.headlineMedium),
        const SizedBox(height: AppSpacing.xsmall),
        Text(book.authorLabel, style: Theme.of(context).textTheme.bodyLarge),
        const SizedBox(height: AppSpacing.small),
        Text(
          'MOCK DATA · ${book.language.name.toUpperCase()} · ${book.format.name.toUpperCase()}',
        ),
        const SizedBox(height: AppSpacing.large),
        SizedBox(
          width: double.infinity,
          child: PillButton(
            label: 'Download',
            icon: Icons.download_outlined,
            onPressed: () => ScaffoldMessenger.of(context).showSnackBar(
              const SnackBar(
                content: Text(
                  'STUB TODO: Implement download and reading in a later phase.',
                ),
              ),
            ),
          ),
        ),
        const SizedBox(height: AppSpacing.xlarge),
        Text('About this book', style: Theme.of(context).textTheme.titleLarge),
        const SizedBox(height: AppSpacing.small),
        Text(book.description, style: Theme.of(context).textTheme.bodyLarge),
        const SizedBox(height: AppSpacing.xlarge),
        Text(
          'License and attribution',
          style: Theme.of(context).textTheme.titleLarge,
        ),
        const SizedBox(height: AppSpacing.small),
        Card(
          child: Padding(
            padding: const EdgeInsets.all(AppSpacing.large),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: <Widget>[
                _MetadataRow(label: 'Source', value: book.source),
                const Divider(),
                _MetadataRow(label: 'License', value: book.license),
                const Divider(),
                _MetadataRow(label: 'Attribution', value: book.attribution),
                const Divider(),
                _MetadataRow(
                  label: 'Permission status',
                  value: book.permissionStatus,
                ),
              ],
            ),
          ),
        ),
      ],
    );
  }
}

class _MetadataRow extends StatelessWidget {
  const _MetadataRow({required this.label, required this.value});

  final String label;
  final String value;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: AppSpacing.small),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: <Widget>[
          Text(label, style: Theme.of(context).textTheme.labelLarge),
          const SizedBox(height: AppSpacing.xsmall),
          Text(value, style: Theme.of(context).textTheme.bodyMedium),
        ],
      ),
    );
  }
}

class _DetailsErrorState extends StatelessWidget {
  const _DetailsErrorState({required this.onRetry});

  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: <Widget>[
          const ErrorState(
            title: 'Book details are unavailable',
            description: 'Please retry loading this sample book.',
          ),
          PillButton(label: 'Retry', onPressed: onRetry),
        ],
      ),
    );
  }
}
